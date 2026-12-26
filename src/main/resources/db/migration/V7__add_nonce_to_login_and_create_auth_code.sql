delete from login_state;

alter table login_state
    add column nonce_hash varchar(64) not null;

create table auth_code (
    code_hash varchar(64) not null,
    user_id bigint not null,
    nonce_hash varchar(64) not null,
    is_new_user bit not null,
    expires_at datetime(6) not null,
    primary key (code_hash),
    constraint fk_auth_code_user foreign key (user_id) references users (id)
) engine=InnoDB;
