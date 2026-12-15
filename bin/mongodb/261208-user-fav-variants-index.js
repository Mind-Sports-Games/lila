// The favourite count on a library hub counts the enabled users who starred the variant.
// Builds online: mongo <db> bin/mongodb/261208-user-fav-variants-index.js
db.user4.createIndex({ favVariants: 1 }, { partialFilterExpression: { favVariants: { $exists: true } } });
