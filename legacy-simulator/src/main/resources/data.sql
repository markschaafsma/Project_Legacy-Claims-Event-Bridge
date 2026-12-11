-- Seed data for the legacy claims table.
-- ON CONFLICT guard means this is safe to run every startup without
-- duplicating rows once claim_number values already exist.

INSERT INTO claims (claim_number, claimant_name, status, amount, created_at, updated_at) VALUES
    ('CLM-1001', 'Alice Nguyen',    'SUBMITTED', 2450.00,  now(), now()),
    ('CLM-1002', 'Brendan O''Rourke','SUBMITTED', 875.50,  now(), now()),
    ('CLM-1003', 'Chidi Okafor',    'SUBMITTED', 12300.00, now(), now()),
    ('CLM-1004', 'Diya Patel',      'SUBMITTED', 340.00,   now(), now()),
    ('CLM-1005', 'Ethan Walsh',     'SUBMITTED', 5600.75,  now(), now()),
    ('CLM-1006', 'Fatima Haidari',  'SUBMITTED', 990.00,   now(), now()),
    ('CLM-1007', 'George Kalantzis','SUBMITTED', 15200.00, now(), now()),
    ('CLM-1008', 'Hana Suzuki',     'SUBMITTED', 4100.00,  now(), now()),
    ('CLM-1009', 'Ivan Petrov',     'SUBMITTED', 720.20,   now(), now()),
    ('CLM-1010', 'Jasmine Lee',     'SUBMITTED', 3050.00,  now(), now()),
    ('CLM-1011', 'Kofi Mensah',     'SUBMITTED', 8800.00,  now(), now()),
    ('CLM-1012', 'Lucia Fernandez', 'SUBMITTED', 1250.00,  now(), now()),
    ('CLM-1013', 'Mohammed Al-Sayed','SUBMITTED', 610.00,  now(), now()),
    ('CLM-1014', 'Nadia Kowalski',  'SUBMITTED', 22000.00, now(), now()),
    ('CLM-1015', 'Owen Fitzgerald', 'SUBMITTED', 430.00,   now(), now()),
    ('CLM-1016', 'Priya Raman',     'SUBMITTED', 1890.00,  now(), now()),
    ('CLM-1017', 'Quinn Ashworth',  'SUBMITTED', 6700.00,  now(), now()),
    ('CLM-1018', 'Rosa Delgado',    'SUBMITTED', 275.00,   now(), now()),
    ('CLM-1019', 'Sione Taufa',     'SUBMITTED', 9450.00,  now(), now()),
    ('CLM-1020', 'Tara McAllister', 'SUBMITTED', 1600.00,  now(), now()),
    ('CLM-1021', 'John Brown',      'SUBMITTED', 1800.00,  now(), now()),
    ('CLM-1022', 'Brian Freedman',  'SUBMITTED', 600.00,   now(), now()),
    ('CLM-1023', 'Kim Lazenby',     'SUBMITTED', 4600.00,  now(), now()),
    ('CLM-1024', 'Chris Reiah',     'SUBMITTED', 2300.00,  now(), now()),
    ('CLM-1025', 'Nathan Lyon',     'SUBMITTED', 4400.00,  now(), now()),
    ('CLM-1026', 'Lucy Ball',       'SUBMITTED', 900.00,   now(), now()),
    ('CLM-1027', 'John Osbourne',   'SUBMITTED', 3250.00,  now(), now()),
    ('CLM-1028', 'Sara Lorenz',     'SUBMITTED', 1856.00,  now(), now()),
    ('CLM-1029', 'James Tallerico', 'SUBMITTED', 890.00,   now(), now()),
    ('CLM-1030', 'Jim James',       'SUBMITTED', 4150.00,  now(), now())
ON CONFLICT (claim_number) DO NOTHING;
