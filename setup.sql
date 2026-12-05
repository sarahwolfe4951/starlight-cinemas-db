create table users
(
    user_id int generated always as identity primary key,
    username varchar(50) unique not null,
    role varchar(50) not null,
    display_name varchar(100) not null,
    work_email varchar(100) unique not null,
    hourly_wage numeric(6, 2) not null
);

create table movies
(
    movie_id int generated always as identity primary key,
    title varchar(150) not null,
    rating varchar(10) not null,
    auditorium int not null,
    showtime timestamp not null
);

create table loyalty_members
(
    member_id int generated always as identity primary key,
    member_name varchar(100) not null,
    points_balance int not null default 0,
    personal_email varchar(100) unique not null
);

create table sales
(
    sale_id int generated always as identity primary key,
    movie_id int not null references movies(movie_id),
    recorded_by_user_id int not null references users(user_id),
    item_type varchar(50) not null,
    amount numeric(8, 2) not null,
    sale_date timestamp not null default current_timestamp
);



insert into users (username, role, display_name, work_email, hourly_wage) values
    ('jdoe', 'Team Member', 'Jordan Doe', 'jdoe@starlightcinemas.ex', 12.50),
    ('mchen', 'Shift Supervisor', 'Maya Chen', 'mchen@starlightcinemas.ex', 16.00),
    ('rpatel', 'General Manager', 'Raj Patel', 'rpatel@starlightcinemas.ex', 35.00),
    ('alopez', 'HR Payroll', 'Alex Lopez', 'alopez@starlightcinemas.ex', 25.00);

insert into movies (title, rating, auditorium, showtime) values
    ('Galaxy Drifters', 'PG-13', 1, '2026-12-08 19:00:00'),
    ('Midnight at the Arcade', 'PG', 2, '2026-12-08 19:30:00'),
    ('The Last Project', 'R', 3, '2026-12-08 20:15:00');

insert into loyalty_members (member_name, points_balance, personal_email) values
    ('Taylor Brooks', 450, 'tbrooks@email.ex'),
    ('Samira Vance', 1200, 'svance@email.ex'),
    ('Chris Miller', 150, 'cmiller@email.ex');

insert into sales (movie_id, recorded_by_user_id, item_type, amount) values
    (1, 1, 'Adult Ticket', 12.00),
    (1, 1, 'Large Popcorn & Soda', 16.50),
    (2, 1, 'Matinee Ticket', 10.00);



create role team_member with login password :'team_member_pw';
create role shift_supervisor with login password :'shift_supervisor_pw';
create role general_manager with login password :'general_manager_pw';
create role hr_payroll with login password :'hr_payroll_pw';

revoke all on all tables in schema public from public;
grant usage on schema public to team_member, shift_supervisor, general_manager, hr_payroll;



-- Team Member - Check showtimes, ring up sales, sign up loyalty members
grant select on movies to team_member;
grant insert on sales to team_member;
grant insert on loyalty_members to team_member;
grant select (member_id, member_name, points_balance) on loyalty_members to team_member;

-- Shift Supervisor - Manage showtimes, view staff roster, check loyalty points
grant select, insert, update on movies to shift_supervisor;
grant select (user_id, username, role, display_name, work_email) on users to shift_supervisor;
grant select (member_id, member_name, points_balance) on loyalty_members to shift_supervisor;

-- General Manager - Audit sales/revenue, view loyalty & non-wage staff roster
grant select on movies, sales, loyalty_members to general_manager;
grant select (user_id, username, role, display_name, work_email) on users to general_manager;

-- HR/Payroll - Full read/insert/update on employee records
grant select, insert, update on users to hr_payroll;