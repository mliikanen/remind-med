CREATE TABLE plannedDose (
    med TEXT NOT NULL,
    planned TEXT NOT NULL,
    PRIMARY KEY (med, planned)
);
CREATE TABLE dose (
    med TEXT NOT NULL,
    planned TEXT NOT NULL,
    status TEXT NOT NULL,
    answeredAt INTEGER,
    PRIMARY KEY (med, planned)
);
CREATE TABLE phase (
    id INTEGER NOT NULL PRIMARY KEY CHECK (id = 0),
    kind TEXT NOT NULL,
    moment INTEGER,
    presses INTEGER,
    lastPress INTEGER,
    missedReminders INTEGER NOT NULL
);
