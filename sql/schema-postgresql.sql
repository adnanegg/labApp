-- AUTO-VISA: schema for PostgreSQL 13 and later.
-- Create the database first: createdb autovisa
-- Warning: this script starts again from an empty database.
DROP SCHEMA public CASCADE;
CREATE SCHEMA public;

CREATE TABLE vehicle (
  plate_number VARCHAR(20)  NOT NULL PRIMARY KEY,
  category     VARCHAR(10)  NOT NULL,
  make         VARCHAR(50)  NOT NULL,
  model        VARCHAR(50)  NOT NULL,
  colour       VARCHAR(30)  NOT NULL,
  owner        VARCHAR(100) NOT NULL,
  valid_until  DATE
);

CREATE TABLE app_user (
  id               SERIAL       PRIMARY KEY,
  username         VARCHAR(40)  NOT NULL UNIQUE,
  password_hash    VARCHAR(200) NOT NULL,
  last_name        VARCHAR(50)  NOT NULL,
  first_name       VARCHAR(50)  NOT NULL,
  role             VARCHAR(12)  NOT NULL,
  inspection_count INT          NOT NULL DEFAULT 0,
  active           BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE device (
  id               SERIAL      PRIMARY KEY,
  serial_number    VARCHAR(40) NOT NULL UNIQUE,
  description      VARCHAR(80) NOT NULL,
  driver_code      VARCHAR(20) NOT NULL,
  calibrated_until DATE        NOT NULL,
  active           BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE TABLE certification (
  inspector_id INT  NOT NULL,
  device_id    INT  NOT NULL,
  obtained_on  DATE NOT NULL,
  expires_on   DATE NOT NULL,
  PRIMARY KEY (inspector_id, device_id),
  FOREIGN KEY (inspector_id) REFERENCES app_user (id),
  FOREIGN KEY (device_id) REFERENCES device (id)
);

CREATE TABLE lane (
  number INT         NOT NULL PRIMARY KEY,
  label  VARCHAR(30) NOT NULL
);

CREATE TABLE inspection (
  number       BIGINT      NOT NULL PRIMARY KEY,
  plate_number VARCHAR(20) NOT NULL,
  inspector_id INT         NOT NULL,
  lane_number  INT         NOT NULL,
  opened_at    TIMESTAMP   NOT NULL,
  state        VARCHAR(25) NOT NULL,
  end_reason   VARCHAR(255),
  FOREIGN KEY (plate_number) REFERENCES vehicle (plate_number),
  FOREIGN KEY (inspector_id) REFERENCES app_user (id),
  FOREIGN KEY (lane_number) REFERENCES lane (number)
);
CREATE INDEX idx_inspection_opened ON inspection (opened_at);
CREATE INDEX idx_inspection_state ON inspection (state);

-- Composition: the report and its lines disappear with the inspection (CASCADE).
CREATE TABLE report (
  inspection_number BIGINT  NOT NULL,
  round             INT     NOT NULL,
  closed_at         TIMESTAMP,
  verdict           VARCHAR(15),
  immobilised       BOOLEAN NOT NULL DEFAULT FALSE,
  reason            VARCHAR(255),
  PRIMARY KEY (inspection_number, round),
  FOREIGN KEY (inspection_number) REFERENCES inspection (number) ON DELETE CASCADE
);
CREATE INDEX idx_report_closed ON report (closed_at);

-- Association: the device and the inspector outlive the lines that mention them.
CREATE TABLE report_line (
  inspection_number BIGINT      NOT NULL,
  round             INT         NOT NULL,
  point_code        VARCHAR(20) NOT NULL,
  position          INT         NOT NULL,
  severity          VARCHAR(10) NOT NULL,
  value             DOUBLE PRECISION,
  notes             VARCHAR(255),
  inspector_id      INT         NOT NULL,
  device_id         INT,
  recorded_at       TIMESTAMP   NOT NULL,
  PRIMARY KEY (inspection_number, round, point_code),
  FOREIGN KEY (inspection_number, round) REFERENCES report (inspection_number, round) ON DELETE CASCADE,
  FOREIGN KEY (inspector_id) REFERENCES app_user (id),
  FOREIGN KEY (device_id) REFERENCES device (id)
);

CREATE TABLE invoice (
  number            BIGINT        NOT NULL PRIMARY KEY,
  inspection_number BIGINT        NOT NULL,
  round             INT           NOT NULL,
  issued_at         TIMESTAMP     NOT NULL,
  customer          VARCHAR(100)  NOT NULL,
  plate_number      VARCHAR(20)   NOT NULL,
  description       VARCHAR(100)  NOT NULL,
  amount_excl_tax   DECIMAL(10,2) NOT NULL,
  UNIQUE (inspection_number, round),
  FOREIGN KEY (inspection_number, round) REFERENCES report (inspection_number, round)
);

CREATE TABLE counter (
  name  VARCHAR(20) NOT NULL PRIMARY KEY,
  value BIGINT      NOT NULL
);

CREATE TABLE event_log (
  id          BIGSERIAL    PRIMARY KEY,
  recorded_at TIMESTAMP    NOT NULL,
  kind        VARCHAR(10)  NOT NULL,
  user_name   VARCHAR(100) NOT NULL,
  operation   VARCHAR(150) NOT NULL,
  detail      VARCHAR(500) NOT NULL
);
CREATE INDEX idx_event_log_date ON event_log (recorded_at);

-- Last safeguard: even outside the application, a recorded value cannot be changed.
CREATE FUNCTION refuse_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION 'A recorded report line can no longer be changed';
END $$;
CREATE TRIGGER report_line_frozen BEFORE UPDATE ON report_line
  FOR EACH ROW EXECUTE FUNCTION refuse_change();
