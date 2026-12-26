create table login_state (
    state varchar(64) not null,
    code_verifier varchar(128) not null,
    redirect_uri varchar(255) not null,
    expires_at datetime(6) not null,
    primary key (state)
) engine=InnoDB;

create table refresh_token (
    id bigint not null auto_increment,
    user_id bigint not null,
    token_hash varchar(64) not null,
    expires_at datetime(6) not null,
    primary key (id),
    constraint uk_refresh_token_token_hash unique (token_hash),
    constraint fk_refresh_token_user foreign key (user_id) references users (id)
) engine=InnoDB;
