CREATE TABLE outlet (
    outlet_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name      VARCHAR(255) NOT NULL
);

CREATE TABLE app_user (
    user_id   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name      VARCHAR(255) NOT NULL,
    username  VARCHAR(255) UNIQUE NOT NULL,
    password  VARCHAR(255) NOT NULL,
    role      VARCHAR(50)  NOT NULL,
    outlet_id UUID         REFERENCES outlet (outlet_id)
);

CREATE TABLE vehicle (
    fin           VARCHAR(17) PRIMARY KEY,
    license_plate VARCHAR(20)  UNIQUE NOT NULL,
    color         VARCHAR(100),
    brand         VARCHAR(100),
    model         VARCHAR(100),
    year          INT,
    mileage       INT
);

CREATE TABLE job (
    job_id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    outlet_id         UUID        NOT NULL REFERENCES outlet (outlet_id),
    user_id           UUID        REFERENCES app_user (user_id),
    vehicle_fin       VARCHAR(17) NOT NULL REFERENCES vehicle (fin),
    acceptance_date   TIMESTAMP   NOT NULL,
    last_modification TIMESTAMP   NOT NULL,
    status            VARCHAR(50) NOT NULL
);
