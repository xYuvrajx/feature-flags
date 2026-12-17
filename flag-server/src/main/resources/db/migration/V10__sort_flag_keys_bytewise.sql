-- The database's default collation skips dashes when sorting, so "new-checkout" came after "newer".
-- Keys are only a-z, 0-9 and dashes: plain byte order sorts them as written.
ALTER TABLE flags ALTER COLUMN key TYPE VARCHAR(100) COLLATE "C";
