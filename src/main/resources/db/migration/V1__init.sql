create table users (
    id bigint not null auto_increment,
    email varchar(255) not null,
    name varchar(255) not null,
    push_enabled bit not null,
    primary key (id),
    constraint uk_users_email unique (email)
) engine=InnoDB;

create table user_subscribed_category (
    user_id bigint not null,
    category enum ('FOOD','DAILY','STATIONERY','ETC') not null,
    primary key (user_id, category),
    constraint fk_user_subscribed_category_user foreign key (user_id) references users (id)
) engine=InnoDB;

create table push_token (
    id bigint not null auto_increment,
    token varchar(512) not null,
    user_id bigint not null,
    primary key (id),
    constraint uk_push_token_token unique (token),
    constraint fk_push_token_user foreign key (user_id) references users (id)
) engine=InnoDB;

create table group_buy (
    id bigint not null auto_increment,
    owner_id bigint not null,
    title varchar(255) not null,
    category enum ('FOOD','DAILY','STATIONERY','ETC') not null,
    description varchar(2000) not null,
    shipping_fee integer not null,
    deadline datetime(6) not null,
    status enum ('RECRUITING','CLOSED','COMPLETED','CANCELED') not null,
    final_shipping_fee integer,
    created_at datetime(6) not null,
    primary key (id),
    constraint fk_group_buy_owner foreign key (owner_id) references users (id)
) engine=InnoDB;

create table group_buy_option (
    id bigint not null auto_increment,
    group_buy_id bigint not null,
    name varchar(255) not null,
    price integer not null,
    sold_out bit not null,
    primary key (id),
    constraint fk_group_buy_option_group_buy foreign key (group_buy_id) references group_buy (id)
) engine=InnoDB;

create table group_buy_notice (
    id bigint not null auto_increment,
    group_buy_id bigint not null,
    title varchar(255) not null,
    content varchar(2000) not null,
    created_at datetime(6) not null,
    primary key (id),
    constraint fk_group_buy_notice_group_buy foreign key (group_buy_id) references group_buy (id)
) engine=InnoDB;

create table pickup_slot (
    id bigint not null auto_increment,
    group_buy_id bigint not null,
    start_at datetime(6) not null,
    end_at datetime(6) not null,
    location varchar(255) not null,
    primary key (id),
    constraint fk_pickup_slot_group_buy foreign key (group_buy_id) references group_buy (id)
) engine=InnoDB;

create table favorite (
    id bigint not null auto_increment,
    user_id bigint not null,
    group_buy_id bigint not null,
    primary key (id),
    constraint uk_favorite_user_group_buy unique (user_id, group_buy_id),
    constraint fk_favorite_user foreign key (user_id) references users (id),
    constraint fk_favorite_group_buy foreign key (group_buy_id) references group_buy (id)
) engine=InnoDB;

create table participation (
    id bigint not null auto_increment,
    user_id bigint not null,
    group_buy_id bigint not null,
    final_amount integer,
    pickup_slot_id bigint,
    primary key (id),
    constraint uk_participation_user_group_buy unique (user_id, group_buy_id),
    constraint fk_participation_user foreign key (user_id) references users (id),
    constraint fk_participation_group_buy foreign key (group_buy_id) references group_buy (id),
    constraint fk_participation_pickup_slot foreign key (pickup_slot_id) references pickup_slot (id)
) engine=InnoDB;

create table participation_item (
    id bigint not null auto_increment,
    participation_id bigint not null,
    option_id bigint not null,
    quantity integer not null,
    primary key (id),
    constraint fk_participation_item_participation foreign key (participation_id) references participation (id),
    constraint fk_participation_item_option foreign key (option_id) references group_buy_option (id)
) engine=InnoDB;

create table payment (
    id bigint not null auto_increment,
    participation_id bigint not null,
    amount integer not null,
    status enum ('PENDING','REPORTED','CONFIRMED','REJECTED') not null,
    reported_at datetime(6),
    primary key (id),
    constraint fk_payment_participation foreign key (participation_id) references participation (id)
) engine=InnoDB;
