alter table setting add column activeStartTime varchar(64);
update setting set activeStartTime='00:00';

alter table setting add column activeEndTime varchar(64);
update setting set activeEndTime='23:59';