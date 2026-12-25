create table notification (
    id bigint not null auto_increment,
    user_id bigint not null,
    group_buy_id bigint not null,
    type varchar(40) not null,
    event_key varchar(100) not null,
    message varchar(500) not null,
    created_at datetime(6) not null,
    read_at datetime(6),
    primary key (id),
    constraint uk_notification_recipient_event unique (user_id, type, event_key),
    constraint fk_notification_user foreign key (user_id) references users (id) on delete cascade,
    constraint fk_notification_group_buy foreign key (group_buy_id) references group_buy (id) on delete cascade,
    index idx_notification_user_id (user_id, id),
    index idx_notification_unread (user_id, read_at)
) engine=InnoDB;

create table notification_disabled_type (
    user_id bigint not null,
    type varchar(40) not null,
    primary key (user_id, type),
    constraint fk_notification_disabled_type_user foreign key (user_id) references users (id) on delete cascade
) engine=InnoDB;

create table notification_event (
    group_buy_id bigint not null,
    type varchar(40) not null,
    occurrence varchar(70) not null,
    primary key (group_buy_id, type, occurrence),
    constraint fk_notification_event_group_buy foreign key (group_buy_id) references group_buy (id) on delete cascade
) engine=InnoDB;

create table notification_category_queue (
    group_buy_id bigint not null,
    category varchar(20) not null,
    queued_at datetime(6) not null,
    primary key (group_buy_id),
    constraint fk_notification_category_group_buy foreign key (group_buy_id) references group_buy (id) on delete cascade,
    index idx_notification_category_queue_time (queued_at, group_buy_id)
) engine=InnoDB;

create index idx_subscribed_category_lookup on user_subscribed_category (category, user_id);
