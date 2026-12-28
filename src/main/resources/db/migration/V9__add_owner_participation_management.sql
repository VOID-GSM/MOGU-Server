alter table group_buy modify status enum ('RECRUITING','CLOSED','COMPLETED','CANCELED','PAYMENT_COMPLETED','ORDER_COMPLETED') not null;

alter table participation
    add column picked_up bit not null default b'0';

create table refund (
    id bigint not null auto_increment,
    payment_id bigint not null,
    amount bigint not null,
    recorded_at datetime(6) not null,
    primary key (id),
    constraint uk_refund_payment unique (payment_id),
    constraint fk_refund_payment foreign key (payment_id) references payment (id)
) engine=InnoDB;
