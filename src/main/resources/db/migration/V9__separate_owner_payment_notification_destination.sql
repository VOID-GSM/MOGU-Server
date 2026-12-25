alter table notification modify column group_buy_id bigint null;

update notification
set group_buy_id = null
where type = 'OWNER_PAYMENT_REVIEW_REMINDER';
