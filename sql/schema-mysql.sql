-- AUTO-VISA: schema for MySQL 8 / MariaDB 10.4 and later.
-- Warning: this script starts again from an empty database.
DROP DATABASE IF EXISTS autovisa;
CREATE DATABASE autovisa CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE autovisa;

CREATE TABLE vehicle (
  plate_number VARCHAR(20)  NOT NULL PRIMARY KEY,
  category     VARCHAR(10)  NOT NULL,
  make         VARCHAR(50)  NOT NULL,
  model        VARCHAR(50)  NOT NULL,
  colour       VARCHAR(30)  NOT NULL,
  owner        VARCHAR(100) NOT NULL,
  valid_until  DATE
) ENGINE=InnoDB;

CREATE TABLE app_user (
  id               INT          AUTO_INCREMENT PRIMARY KEY,
  username         VARCHAR(40)  NOT NULL UNIQUE,
  password_hash    VARCHAR(200) NOT NULL,
  last_name        VARCHAR(50)  NOT NULL,
  first_name       VARCHAR(50)  NOT NULL,
  role             VARCHAR(12)  NOT NULL,
  inspection_count INT          NOT NULL DEFAULT 0,
  active           BOOLEAN      NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE device (
  id               INT         AUTO_INCREMENT PRIMARY KEY,
  serial_number    VARCHAR(40) NOT NULL UNIQUE,
  description      VARCHAR(80) NOT NULL,
  driver_code      VARCHAR(20) NOT NULL,
  calibrated_until DATE        NOT NULL,
  active           BOOLEAN     NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE certification (
  inspector_id INT  NOT NULL,
  device_id    INT  NOT NULL,
  obtained_on  DATE NOT NULL,
  expires_on   DATE NOT NULL,
  PRIMARY KEY (inspector_id, device_id),
  FOREIGN KEY (inspector_id) REFERENCES app_user (id),
  FOREIGN KEY (device_id) REFERENCES device (id)
) ENGINE=InnoDB;

CREATE TABLE lane (
  number INT         NOT NULL PRIMARY KEY,
  label  VARCHAR(30) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE inspection (
  number       BIGINT      NOT NULL PRIMARY KEY,
  plate_number VARCHAR(20) NOT NULL,
  inspector_id INT         NOT NULL,
  lane_number  INT         NOT NULL,
  opened_at    DATETIME    NOT NULL,
  state        VARCHAR(25) NOT NULL,
  end_reason   VARCHAR(255),
  FOREIGN KEY (plate_number) REFERENCES vehicle (plate_number),
  FOREIGN KEY (inspector_id) REFERENCES app_user (id),
  FOREIGN KEY (lane_number) REFERENCES lane (number)
) ENGINE=InnoDB;
CREATE INDEX idx_inspection_opened ON inspection (opened_at);
CREATE INDEX idx_inspection_state ON inspection (state);

-- Composition: the report and its lines disappear with the inspection (CASCADE).
CREATE TABLE report (
  inspection_number BIGINT  NOT NULL,
  round             INT     NOT NULL,
  closed_at         DATETIME,
  verdict           VARCHAR(15),
  immobilised       BOOLEAN NOT NULL DEFAULT FALSE,
  reason            VARCHAR(255),
  PRIMARY KEY (inspection_number, round),
  FOREIGN KEY (inspection_number) REFERENCES inspection (number) ON DELETE CASCADE
) ENGINE=InnoDB;
CREATE INDEX idx_report_closed ON report (closed_at);

-- Association: the device and the inspector outlive the lines that mention them.
CREATE TABLE report_line (
  inspection_number BIGINT      NOT NULL,
  round             INT         NOT NULL,
  point_code        VARCHAR(20) NOT NULL,
  position          INT         NOT NULL,
  severity          VARCHAR(10) NOT NULL,
  value             DOUBLE,
  notes             VARCHAR(255),
  inspector_id      INT         NOT NULL,
  device_id         INT,
  recorded_at       DATETIME    NOT NULL,
  PRIMARY KEY (inspection_number, round, point_code),
  FOREIGN KEY (inspection_number, round) REFERENCES report (inspection_number, round) ON DELETE CASCADE,
  FOREIGN KEY (inspector_id) REFERENCES app_user (id),
  FOREIGN KEY (device_id) REFERENCES device (id)
) ENGINE=InnoDB;

CREATE TABLE invoice (
  number            BIGINT        NOT NULL PRIMARY KEY,
  inspection_number BIGINT        NOT NULL,
  round             INT           NOT NULL,
  issued_at         DATETIME      NOT NULL,
  customer          VARCHAR(100)  NOT NULL,
  plate_number      VARCHAR(20)   NOT NULL,
  description       VARCHAR(100)  NOT NULL,
  amount_excl_tax   DECIMAL(10,2) NOT NULL,
  UNIQUE (inspection_number, round),
  FOREIGN KEY (inspection_number, round) REFERENCES report (inspection_number, round)
) ENGINE=InnoDB;

CREATE TABLE counter (
  name  VARCHAR(20) NOT NULL PRIMARY KEY,
  value BIGINT      NOT NULL
) ENGINE=InnoDB;

CREATE TABLE event_log (
  id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
  recorded_at DATETIME     NOT NULL,
  kind        VARCHAR(10)  NOT NULL,
  user_name   VARCHAR(100) NOT NULL,
  operation   VARCHAR(150) NOT NULL,
  detail      VARCHAR(500) NOT NULL
) ENGINE=InnoDB;
CREATE INDEX idx_event_log_date ON event_log (recorded_at);

-- Last safeguard: even outside the application, a recorded value cannot be changed.
CREATE TRIGGER report_line_frozen BEFORE UPDATE ON report_line
  FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A recorded report line can no longer be changed';
