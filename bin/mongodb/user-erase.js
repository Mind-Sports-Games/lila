// GDPR erasure of one closed account (PLA-1791).
//
// Run `gdpr erase <username> forever` from the CLI first; once its eraseAt has passed:
//
//   ERASE_USER=<username> mongosh <db> bin/mongodb/user-erase.js                   # dry run: counts only
//   ERASE_USER=<username> ERASE_COMMIT=yes mongosh <db> bin/mongodb/user-erase.js  # erase
//
// ERASE_FORCE=yes skips the eraseAt-has-passed guard.
// ERASE_FULL=yes erases a dirty account as if it were clean, also one already reduced to a stub.
//
// Clean account: every record is deleted or anonymised and the user4 document is deleted,
// freeing the username. Dirty account (boost/engine/troll/alt): moderation records are kept
// and user4 becomes a closed stub that locks the name and still decodes as a User, so mod
// pages that load it keep working.
//
// Assumes study and puzzle collections live in this same database
//
// Several lookups (every chat, one pass over every study chapter, activity follows, perf stats,
// eval cache, pairings, reports) have no index, so a run against production can take minutes.
//
// Any new collection or field holding a user id must be added here.

const env = typeof process !== 'undefined' ? process.env : {};
const username = env.ERASE_USER || (typeof eraseUser !== 'undefined' ? eraseUser : '');
const commit = (env.ERASE_COMMIT || (typeof eraseCommit !== 'undefined' ? eraseCommit : '')) === 'yes';
const force = (env.ERASE_FORCE || (typeof eraseForce !== 'undefined' ? eraseForce : '')) === 'yes';
const full = (env.ERASE_FULL || (typeof eraseFull !== 'undefined' ? eraseFull : '')) === 'yes';

if (!username) throw 'Set ERASE_USER=<username>';
const uid = username.toLowerCase();
if (!/^[a-z0-9_-]{2,30}$/.test(uid)) throw `Invalid username ${username}`;
if (['ghost', 'playstrategy', 'mso'].includes(uid)) throw `Refusing to erase ${uid}`;

const user = db.user4.findOne({ _id: uid });
if (!user) throw `No such user ${uid}`;
const dirtyMarks = ['boost', 'engine', 'troll', 'alt'];
const marked = (user.marks || []).some(m => dirtyMarks.includes(m));
const dirty = marked && !full;
const finishingStub = !!user.erasedAt && marked && full;

if (user.erasedAt && !finishingStub)
  throw `${uid} was already erased on ${user.erasedAt}${marked ? '; ERASE_FULL=yes erases the stub too' : ''}`;
if (user.enabled !== false) throw `${uid} is not closed: close the account first`;
if (!finishingStub) {
  if (!user.eraseAt) throw `${uid} has no eraseAt: run "gdpr erase ${uid} forever" first`;
  if (user.eraseAt > new Date() && !force) throw `${uid} eraseAt ${user.eraseAt} has not passed yet`;
}
const now = new Date();
const escaped = uid.replace(/[-]/g, '\\-');
const ghost = 'ghost';

const kind = dirty
  ? 'dirty: stub kept'
  : finishingStub
    ? `dirty stub erased on ${user.erasedAt.toISOString()}, ERASE_FULL: deleted`
    : marked
      ? 'dirty, ERASE_FULL: deleted'
      : 'clean: deleted';
print(`\n${commit ? 'ERASING' : 'DRY RUN for'} ${user.username} (${kind})`);
print(`marks: ${JSON.stringify(user.marks || [])}, games: ${(user.count && user.count.game) || 0}\n`);
if (commit) sleep(5000);

const leftovers = [];

function show(label, n) {
  print(`${commit ? 'done' : 'would'}  ${String(n).padStart(7)}  ${label}`);
}

function update(label, coll, filter, change, opts) {
  if (!commit) return show(label, db[coll].countDocuments(filter));
  show(label, db[coll].updateMany(filter, change, opts || {}).modifiedCount);
  leftovers.push({ label, coll, filter });
}

function remove(label, coll, filter) {
  if (!commit) return show(label, db[coll].countDocuments(filter));
  show(label, db[coll].deleteMany(filter).deletedCount);
  leftovers.push({ label, coll, filter });
}

function randomGhostId() {
  const chars = 'abcdefghijklmnopqrstuvwxyz0123456789';
  let id = '!';
  for (let i = 0; i < 8; i++) id += chars[Math.floor(Math.random() * chars.length)];
  return id;
}

// Organisers type usernames into free-text settings, one entry per line.
function stripUserLines(label, coll, field) {
  const token = new RegExp(`(^|\\s)${escaped}(\\s|$)`, 'i');
  const filter = { [field]: new RegExp(`(^|\\s)${escaped}(\\s|$)`, 'im') };
  if (!commit) return show(label, db[coll].countDocuments(filter));
  let n = 0;
  db[coll].find(filter, { [field]: 1 }).forEach(doc => {
    const value = field.split('.').reduce((o, k) => o && o[k], doc);
    const kept = value
      .split(/\r?\n/)
      .filter(line => !token.test(line))
      .join('\n');
    db[coll].updateOne({ _id: doc._id }, { $set: { [field]: kept } });
    n++;
  });
  show(label, n);
}

// The username as a whole word, in any case: "bob" matches "Bob vs Alice" and "bob's Study", not "bobby".
// A username can also be an ordinary word, so this is only applied to names known to be about the player.
const nameWord = `(^|[^a-z0-9_-])${escaped}`;
const nameFilter = new RegExp(`${nameWord}([^a-z0-9_-]|$)`, 'i');
const nameReplace = new RegExp(`${nameWord}(?=[^a-z0-9_-]|$)`, 'gi');
const anonymiseName = name => name.replace(nameReplace, '$1Anonymous');

function showRenames(label, renames) {
  show(label, renames.length);
  renames.slice(0, 50).forEach(r => print(`             ${JSON.stringify(r.from)} -> ${JSON.stringify(r.to)}`));
  if (renames.length > 50) print(`             ... and ${renames.length - 50} more`);
}

// ---- Chats: every line the player wrote, in any chat (games, tournaments, studies, teams...)

print('-- chats');
const chatLine = new RegExp(`^([A-Za-z]+~)?${escaped}[ !?]`, 'i');
update('chats: lines removed', 'chat', { l: chatLine }, { $pull: { l: chatLine } });

// ---- Games

print('-- games');
// Blanked like us, not unset: the opponent's loss and draw filters read a missing wid as no winner.
update('games: winner id blanked', 'game5', { us: uid, wid: uid }, { $set: { wid: '' } });
update('games: playing id pulled', 'game5', { pl: uid }, { $pull: { pl: uid } });
update('games: importer unset', 'game5', { 'pgni.user': uid }, { $unset: { 'pgni.user': true } });
update('games: player id blanked (ratings kept)', 'game5', { us: uid }, { $set: { 'us.$': '' } });
const pairKey = { _id: new RegExp(`^${escaped}/|/${escaped}$`) };
remove('crosstables', 'crosstable2', pairKey);
remove('matchups', 'matchup', pairKey);
remove('game notes', 'game_note', { _id: new RegExp(`^[a-zA-Z0-9]{8}${escaped}$`) });
remove('imported games count cache', 'cache', { _id: `game:imported:${uid}` });

// ---- Arena tournaments: one fresh ghost id per tournament

print('-- arena tournaments');
const tourIds = Array.from(
  new Set(
    db.tournament_player
      .distinct('tid', { uid })
      .concat(db.tournament_pairing.distinct('tid', { u: uid }))
      .concat(db.tournament2.distinct('_id', { winner: uid })),
  ),
);
show('tournaments given a ghost player', tourIds.length);
if (commit)
  tourIds.forEach(tid => {
    const g = randomGhostId();
    db.tournament_player.updateMany({ tid, uid }, { $set: { uid: g } });
    db.tournament_pairing.updateMany({ tid, u: uid }, { $set: { 'u.$': g } });
    db.tournament2.updateOne({ _id: tid, winner: uid }, { $set: { winner: g } });
  });
update('tournaments: creator to ghost', 'tournament2', { createdBy: uid }, { $set: { createdBy: ghost } });
stripUserLines('tournaments: input ratings line removed', 'tournament2', 'inputPlayerRatings');
remove('tournament leaderboard entries', 'tournament_leaderboard', { u: uid });
remove('shield table entries', 'tournament_shield_table', { u: uid });
if (commit) {
  leftovers.push({ label: 'tournament players', coll: 'tournament_player', filter: { uid } });
  leftovers.push({ label: 'tournament pairings', coll: 'tournament_pairing', filter: { u: uid } });
  leftovers.push({ label: 'tournament winners', coll: 'tournament2', filter: { winner: uid } });
}

// ---- Swiss: one fresh ghost id per swiss; player _id is "<swissId>:<userId>"

print('-- swiss');
const swissIds = Array.from(
  new Set(
    db.swiss_player
      .distinct('s', { u: uid })
      .concat(db.swiss_pairing.distinct('s', { p: uid }))
      .concat(db.swiss.distinct('_id', { winnerId: uid })),
  ),
);
show('swiss given a ghost player', swissIds.length);
if (commit)
  swissIds.forEach(s => {
    const g = randomGhostId();
    db.swiss_player.find({ s, u: uid }).forEach(p => {
      db.swiss_player.insertOne(Object.assign({}, p, { _id: `${s}:${g}`, u: g }));
      db.swiss_player.deleteOne({ _id: p._id });
    });
    db.swiss_pairing.updateMany({ s, p: uid }, { $set: { 'p.$': g } });
    db.swiss_pairing.updateMany({ s, bbp: uid }, { $set: { bbp: g } });
    db.swiss.updateOne({ _id: s, winnerId: uid }, { $set: { winnerId: g } });
  });
update('swiss: creator to ghost', 'swiss', { createdBy: uid }, { $set: { createdBy: ghost } });
stripUserLines('swiss: input ratings line removed', 'swiss', 'settings.ipr');
stripUserLines('swiss: forbidden pairing line removed', 'swiss', 'settings.fp');
if (commit) {
  leftovers.push({ label: 'swiss players', coll: 'swiss_player', filter: { u: uid } });
  leftovers.push({ label: 'swiss pairings', coll: 'swiss_pairing', filter: { p: uid } });
  leftovers.push({ label: 'swiss pairing colours', coll: 'swiss_pairing', filter: { bbp: uid } });
  leftovers.push({ label: 'swiss winners', coll: 'swiss', filter: { winnerId: uid } });
}

// ---- Simuls: one fresh ghost id per simul

print('-- simuls');
const simulFilter = {
  $or: [{ hostId: uid }, { 'applicants.player.user': uid }, { 'pairings.player.user': uid }],
};
const simulIds = db.simul.distinct('_id', simulFilter);
show('simuls given a ghost player', simulIds.length);
if (commit) {
  simulIds.forEach(_id => {
    const g = randomGhostId();
    db.simul.updateOne({ _id, hostId: uid }, { $set: { hostId: g } });
    db.simul.updateOne(
      { _id },
      { $set: { 'applicants.$[a].player.user': g, 'pairings.$[p].player.user': g } },
      { arrayFilters: [{ 'a.player.user': uid }, { 'p.player.user': uid }] },
    );
  });
  leftovers.push({ label: 'simuls', coll: 'simul', filter: simulFilter });
}

// ---- Forum

print('-- forum');
update(
  'forum posts blanked, author to ghost',
  'f_post',
  { userId: uid },
  { $set: { userId: ghost, text: '', erasedAt: now }, $unset: { editHistory: true, author: true } },
);
const reactions = ['+1', '-1', 'laugh', 'thinking', 'heart', 'PlayStrategy', 'horsey'];
update(
  'forum reactions pulled',
  'f_post',
  { $or: reactions.map(r => ({ [`reactions.${r}`]: uid })) },
  { $pull: Object.fromEntries(reactions.map(r => [`reactions.${r}`, uid])) },
);
update('forum topics: author to ghost', 'f_topic', { userId: uid }, { $set: { userId: ghost } });

// ---- Studies

print('-- studies');
const privateStudyIds = db.study.distinct('_id', { ownerId: uid, visibility: 'private' });
remove('private study chapters', 'study_chapter_flat', { studyId: { $in: privateStudyIds } });
remove('private studies', 'study', { _id: { $in: privateStudyIds } });

// Only the player's own studies: new ones are named "<username>'s Study".
const studyRenames = [];
db.study.find({ ownerId: uid, name: nameFilter }, { name: 1 }).forEach(s => {
  const to = anonymiseName(s.name);
  if (to !== s.name) studyRenames.push({ _id: s._id, from: s.name, to });
});
if (commit) studyRenames.forEach(r => db.study.updateOne({ _id: r._id }, { $set: { name: r.to } }));
showRenames('studies: player name in own study name to Anonymous', studyRenames);
if (commit)
  leftovers.push({
    label: 'study names',
    coll: 'study',
    filter: { _id: { $in: studyRenames.map(r => r._id) }, name: nameFilter },
  });

update('studies: owner to ghost', 'study', { ownerId: uid }, { $set: { ownerId: ghost } });
update(
  'studies: membership removed',
  'study',
  { uids: uid },
  { $unset: { [`members.${uid}`]: true }, $pull: { uids: uid } },
);
update('studies: like removed', 'study', { likers: uid }, { $pull: { likers: uid }, $inc: { likes: -1 } });
update('study chapters: owner to ghost', 'study_chapter_flat', { ownerId: uid }, { $set: { ownerId: ghost } });

// One pass over every chapter, in any study, for the two things that hold the player outside their
// own studies. Comment authors are { id, name } objects in the co array of each node of the root:
// comments outlive membership and are copied into clones. A chapter made from the player's game
// copies their name into its P1/P2 tags and its name ("bob - alice").
const playerTag = new RegExp(`^P[12]:${escaped}$`, 'i');
function chaptersAboutPlayer() {
  return db.study_chapter_flat
    .aggregate([
      { $project: { tags: 1, nodes: { $objectToArray: '$root' } } },
      { $match: { $or: [{ tags: playerTag }, { 'nodes.v.co.by.id': uid }] } },
      { $project: { _id: 1 } },
    ])
    .toArray()
    .map(c => c._id);
}
function ghostCommentAuthors(node) {
  if (Array.isArray(node)) return node.reduce((n, x) => n + ghostCommentAuthors(x), 0);
  if (!node || typeof node !== 'object' || node instanceof Date) return 0;
  let n = 0;
  if (node.by && typeof node.by === 'object' && node.by.id === uid) {
    node.by = { id: ghost, name: ghost };
    n++;
  }
  for (const k in node) if (k !== 'by') n += ghostCommentAuthors(node[k]);
  return n;
}
let comments = 0;
let taggedChapters = 0;
const chapterRenames = [];
db.study_chapter_flat.find({ _id: { $in: chaptersAboutPlayer() } }, { root: 1, tags: 1, name: 1 }).forEach(chapter => {
  const set = {};
  const n = ghostCommentAuthors(chapter.root);
  if (n) set.root = chapter.root;
  comments += n;
  const tags = chapter.tags || [];
  if (tags.some(t => playerTag.test(t))) {
    set.tags = tags.map(t => (playerTag.test(t) ? `${t.slice(0, 3)}Anonymous` : t));
    taggedChapters++;
    const name = anonymiseName(chapter.name);
    if (name !== chapter.name) {
      set.name = name;
      chapterRenames.push({ from: chapter.name, to: name });
    }
  }
  if (commit && Object.keys(set).length) db.study_chapter_flat.updateOne({ _id: chapter._id }, { $set: set });
});
show('study comments: author to ghost', comments);
show('study chapters from their games: player tag to Anonymous', taggedChapters);
showRenames('study chapters from their games: player name in chapter name to Anonymous', chapterRenames);
if (commit) leftovers.push({ label: 'study comments and player tags', count: () => chaptersAboutPlayer().length });
remove('study topics', 'study_user_topic', { _id: uid });

// ---- Teams

print('-- teams');
const memberTeamIds = db.team_member.distinct('team', { user: uid });
if (commit) memberTeamIds.forEach(team => db.team.updateOne({ _id: team }, { $inc: { nbMembers: -1 } }));
remove('team memberships', 'team_member', { user: uid });
remove('team join requests', 'team_request', { user: uid });
update('teams: creator to ghost', 'team', { createdBy: uid }, { $set: { createdBy: ghost } });
update('teams: leader removed', 'team', { leaders: uid }, { $pull: { leaders: uid } });

// ---- Other content kept with the player anonymised

print('-- anonymised elsewhere');
update(
  "others' perf stats: best win opponent to ghost",
  'perf_stat',
  { 'bestWins.results.opId': uid },
  { $set: { 'bestWins.results.$[r].opId': ghost } },
  { arrayFilters: [{ 'r.opId': uid }] },
);
update(
  "others' perf stats: worst loss opponent to ghost",
  'perf_stat',
  { 'worstLosses.results.opId': uid },
  { $set: { 'worstLosses.results.$[r].opId': ghost } },
  { arrayFilters: [{ 'r.opId': uid }] },
);
update('plan charges: payer to ghost', 'plan_charge', { userId: uid }, { $set: { userId: ghost } });
update(
  'reports filed: reporter to ghost',
  'report2',
  { 'atoms.by': uid },
  { $set: { 'atoms.$[a].by': ghost } },
  { arrayFilters: [{ 'a.by': uid }] },
);
update('mod notes written: author to ghost', 'note', { from: uid, mod: true }, { $set: { from: ghost } });
update(
  'eval cache: contributor to ghost',
  'eval_cache',
  { 'evals.by': uid },
  { $set: { 'evals.$[e].by': ghost } },
  { arrayFilters: [{ 'e.by': uid }] },
);
update(
  "others' activity: follow removed",
  'activity',
  { $or: [{ 'f.i.ids': uid }, { 'f.o.ids': uid }] },
  { $pull: { 'f.i.ids': uid, 'f.o.ids': uid } },
);
update(
  'bulk pairings: player to ghost',
  'challenge_bulk',
  { $or: [{ 'games.p1': uid }, { 'games.p2': uid }] },
  { $set: { 'games.$[a].p1': ghost, 'games.$[b].p2': ghost } },
  { arrayFilters: [{ 'a.p1': uid }, { 'b.p2': uid }] },
);
update('relays: owner to ghost', 'relay_tour', { ownerId: uid }, { $set: { ownerId: ghost } });
update('events: creator to ghost', 'event', { createdBy: uid }, { $set: { createdBy: ghost } });
update('events: host unset', 'event', { hostedBy: uid }, { $unset: { hostedBy: true } });
update('bot streams: creator to ghost', 'bot_stream', { createdBy: uid }, { $set: { createdBy: ghost } });
update('classes: teacher to ghost', 'clas_clas', { teachers: uid }, { $set: { 'teachers.$': ghost } });
update('classes: creator to ghost', 'clas_clas', { 'created.by': uid }, { $set: { 'created.by': ghost } });

// ---- Deleted outright

print('-- deleted');
const msgThreadIds = db.msg_thread.distinct('_id', { users: uid });
remove('messages', 'msg_msg', { tid: { $in: msgThreadIds } });
remove('message threads', 'msg_thread', { _id: { $in: msgThreadIds } });
remove('old message threads', 'm_thread', {
  $or: [{ visibleByUserIds: uid }, { creatorId: uid }, { invitedId: uid }],
});
remove('notes written', 'note', { from: uid, mod: { $ne: true } });
remove('notifications', 'notify', {
  $or: [
    { notifies: uid },
    { 'content.mentionedBy': uid },
    { 'content.invitedBy': uid },
    { 'content.user': uid },
    { 'content.opponentId': uid },
    { 'content.opponent': uid },
    { 'content.userId': uid },
  ],
});
remove('timeline entries', 'timeline_entry', {
  $or: [
    { users: uid },
    { 'data.userId': uid },
    { 'data.u1': uid },
    { 'data.u2': uid },
    { 'data.opponent': uid },
    { typ: 'stream-start', 'data.id': uid },
  ],
});
remove('timeline unsubscriptions', 'timeline_unsub', { _id: new RegExp(`^${escaped}@`) });
remove('relations', 'relation', { $or: [{ u1: uid }, { u2: uid }] });
remove('preferences', 'pref', { _id: uid });
remove('rating history', 'history3', { _id: uid });
remove('perf stats', 'perf_stat', { _id: new RegExp(`^${escaped}/`) });
remove('rankings', 'ranking', { _id: new RegExp(`^${escaped}:`) });
remove('trophies', 'trophy', { user: uid });
remove('activity', 'activity', { _id: new RegExp(`^${escaped}:`) });
remove('bookmarks', 'bookmark', { u: uid });
remove('learn progress', 'learn_progress', { _id: uid });
remove('practice progress', 'practice_progress', { _id: uid });
remove('onboarding progress', 'progress', { _id: uid });
remove('coordinate scores', 'coordinate_score', { _id: uid });
remove('storm days', 'storm_day', { _id: new RegExp(`^${escaped}:`) });
remove('puzzle rounds', 'puzzle2_round', { u: uid });
remove('insight entries', 'insight', { u: uid });
remove('insight user', 'insight_user', { _id: uid });
remove('push devices', 'push_device', { userId: uid });
remove('push subscriptions', 'push_subscription', { userId: uid });
remove('oauth tokens', 'oauth_access_token', { user_id: uid });
remove('oauth apps', 'oauth_client', { author: uid });
remove('analysis requests', 'analysis_requester', { _id: uid });
remove('fishnet queued work', 'fishnet_analysis', { 'sender.userId': uid });
remove('fishnet clients', 'fishnet_client', { userId: uid });
remove('challenges', 'challenge', { $or: [{ 'challenger.id': uid }, { 'destUser.id': uid }] });
remove('bulk pairings created', 'challenge_bulk', { by: uid });
remove('seeks', 'seek', { 'user.id': uid });
remove('archived seeks', 'seek_archive', { 'user.id': uid });
remove('streamer profile', 'streamer', { _id: uid });
remove('coach profile', 'coach', { _id: uid });
remove('coach reviews written', 'coach_review', { userId: uid });
remove('uploaded images', 'image', { createdBy: uid });
remove('video views', 'video_view', { u: uid });
remove('class student records', 'clas_student', { userId: uid });
remove('class invites', 'clas_invite', { userId: uid });
remove('patron record', 'plan_patron', { _id: uid });

// ---- Moderation records: deleted for a clean account, kept for a dirty one

print(`-- moderation records (${dirty ? 'kept' : 'deleted'})`);
const moderation = [
  ['mod log', 'modlog', { user: uid }],
  ['reports as suspect', 'report2', { user: uid }],
  ['notes about the player', 'note', { to: uid }],
  ['security records', 'security', { user: uid }],
  ['chat timeouts', 'chat_timeout', { user: uid }],
  ['shutup', 'shutup', { _id: uid }],
  ['playbans', 'playban', { _id: uid }],
  ['player assessments', 'player_assessment', { userId: uid }],
  ['irwin report', 'irwin_report', { _id: uid }],
  ['appeal', 'appeal', { _id: uid }],
];
moderation.forEach(([label, coll, filter]) =>
  dirty ? show(`${label} (kept)`, db[coll].countDocuments(filter)) : remove(label, coll, filter),
);

// ---- The user document

print('-- user');
if (dirty) {
  // User.reads needs username, count (every field), enabled and createdAt.
  const count = Object.fromEntries(
    ['ai', 'draw', 'drawH', 'game', 'loss', 'lossH', 'rated', 'win', 'winH'].map(k => [k, 0]),
  );
  const stub = {
    _id: uid,
    username: user.username,
    enabled: false,
    count,
    marks: user.marks,
    prevEmail: user.email || user.prevEmail,
    createdAt: user.createdAt,
    erasedAt: now,
  };
  if (commit) db.user4.replaceOne({ _id: uid }, stub);
  show(`user4 replaced with stub ${JSON.stringify(Object.keys(stub))}`, 1);
} else {
  if (commit) db.user4.deleteOne({ _id: uid });
  show('user4 deleted, username freed', 1);
}

// ---- Leftover check

if (commit) {
  print('\n-- leftover check');
  const left = leftovers
    .map(({ label, coll, filter, count }) => [label, count ? count() : db[coll].countDocuments(filter)])
    .filter(([, n]) => n > 0);
  left.forEach(([label, n]) => print(`LEFT  ${String(n).padStart(7)}  ${label}`));
  print(left.length ? '\nSome records still reference the player: check above.' : 'none');
}

print(`\n${commit ? 'Erased' : 'Dry run done, nothing changed. Re-run with ERASE_COMMIT=yes to erase'} ${uid}.\n`);
