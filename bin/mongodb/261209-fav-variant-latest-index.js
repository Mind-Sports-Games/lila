// A library hub shows the player who most recently starred its game for the first time.
// The collection is new, so this builds instantly: mongo <db> bin/mongodb/261209-fav-variant-latest-index.js
db.fav_variant_latest.createIndex({ v: 1, at: -1 }, { partialFilterExpression: { on: true } });
