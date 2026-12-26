alter table participation modify final_amount bigint;
alter table payment modify amount bigint not null;
