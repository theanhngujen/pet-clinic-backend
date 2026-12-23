-- The key of a Pet's photo in object storage; null while the Pet has none.
alter table customers.pet add column photo_key varchar(200);
