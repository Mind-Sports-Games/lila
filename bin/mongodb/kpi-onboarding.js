//onboarding + allVariants badges per month with running totals, bots excluded (TAB - users)
const ONBOARDING_CORE_KEYS = ['completeProfile', 'kidMode', 'chooseGames', 'playHuman', 'joinTeam', 'playTournament'];
const BADGES_COMPLETED = [
  { $match: { badges: { $exists: true, $ne: {} } } },
  { $lookup: { from: 'user4', localField: '_id', foreignField: '_id', as: 'user' } },
  { $match: { 'user.title': { $ne: 'BOT' } } },
  {
    $project: {
      completed: {
        $filter: {
          input: [
            {
              badge: 'onboarded',
              at: {
                $cond: [
                  { $gte: ['$badges.onboarded.level', 1] },
                  { $max: ONBOARDING_CORE_KEYS.map(k => `$steps.${k}`) },
                  null,
                ],
              },
            },
            {
              badge: 'fullyOnboarded',
              at: { $cond: [{ $gte: ['$badges.onboarded.level', 2] }, '$badges.onboarded.at', null] },
            },
            { badge: 'allVariants', at: '$badges.allVariants.at' },
          ],
          cond: { $eq: [{ $type: '$$this.at' }, 'date'] },
        },
      },
    },
  },
  { $unwind: '$completed' },
];
//prints space-separated, one word per column, so it splits cleanly into the sheet
const BADGE_COLUMNS = ['onboarded', 'fullyOnboarded', 'allVariants'];
const badgeTotals = Object.fromEntries(BADGE_COLUMNS.map(b => [b, 0]));
const badgeRows = db.progress
  .aggregate([
    ...BADGES_COMPLETED,
    {
      $group: {
        _id: { year: { $year: '$completed.at' }, month: { $month: '$completed.at' } },
        ...Object.fromEntries(
          BADGE_COLUMNS.map(b => [b, { $sum: { $cond: [{ $eq: ['$completed.badge', b] }, 1, 0] } }]),
        ),
      },
    },
    { $sort: { '_id.year': 1, '_id.month': 1 } },
  ])
  .toArray()
  .map(r => [r._id.year, r._id.month, ...BADGE_COLUMNS.flatMap(b => [r[b], (badgeTotals[b] += r[b])])]);
print(
  [
    'Year',
    'Month',
    'onboarded',
    'totalOnboarded',
    'fullyOnboarded',
    'totalFullyOnboarded',
    'allVariants',
    'totalAllVariants',
  ].join(' '),
);
badgeRows.reverse().forEach(row => print(row.join(' ')));
