CREATE TABLE med (
    id TEXT NOT NULL PRIMARY KEY,
    name TEXT NOT NULL,
    amount TEXT NOT NULL
);
CREATE TABLE doseDetails (
    med TEXT NOT NULL,
    planned TEXT NOT NULL,
    name TEXT NOT NULL,
    amount TEXT NOT NULL,
    PRIMARY KEY (med, planned)
);
