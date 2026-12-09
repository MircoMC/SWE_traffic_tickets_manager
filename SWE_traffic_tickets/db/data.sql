-- Demo data. Fines follow the same rules as the code: amount = 150 EUR + 10 EUR for every km/h over the limit,
-- due date = 60 days after the detection, owner = owner of the plate at the time of the detection.
-- Password hashes were generated with PBKDF2WithHmacSHA256 (600000 iterations), the same algorithm as
-- PasswordHasher. Demo passwords: see README.md. Clear-text passwords are NOT stored anywhere in the database.

INSERT INTO users (id, tax_code, full_name) VALUES
  (1, 'RSSMRA80A01H501U', 'Mario Rossi'),
  (2, 'LBRGLA85C15F205W', 'Gianluca Bianchi'),
  (3, 'MNCFLV92D20H501X', 'Flavia Mancini'),
  (4, 'VRDVNT78E10L219Y', 'Vincenzo Verde'),
  (5, 'GNNVLD90B02F205Z', 'Valerio Gialli'),
  (6, 'SNTLRA88P45F205K', 'Laura Santoro'),
  (7, 'MRTGPP65M10H501Q', 'Giuseppe Martini'),
  (8, 'NREANN75C41F205T', 'Anna Neri');

-- private accounts (citizen): every person has one
INSERT INTO credentials (user_id, password_salt, password_hash) VALUES
  (1, decode('5a72f7ec1740fa3583a9abbf4f6929bc','hex'), decode('9fab15499809affa0e15fed9c4dd17d309718e07ac39de6bb1f2735d71581817','hex')),
  (2, decode('345c2ab2fe25c93584adda09d13f4c58','hex'), decode('3348da91f1810bbc713f092dd45cbd45b81401cbef970d463f691d7bd71f8313','hex')),
  (3, decode('81e0267c750b95154d88acf03ae7f863','hex'), decode('bb5c723640a16bb6976a9683b333a80d4391aa14acb8613aa16a9845b306c811','hex')),
  (4, decode('81997f39de5d85b464f9a895ba6ed0e7','hex'), decode('cb9fbad59301dc5ea49fbced050d303f7206e58f37df399bf734d5eae6813885','hex')),
  (5, decode('dc42fd7d1c034e7bc2f7d702a60930e8','hex'), decode('18df0f36b0af4c68f1f2720f9eb858e9f428bdfb59a4740b8e8c6d738976a775','hex')),
  (6, decode('967e92c78e9a9583ffc4ec1fd0e6c9cd','hex'), decode('78caf286fe443a93fb109ce04a81a0021de72315ef1fee4e92c1f09f1c500df9','hex')),
  (7, decode('fbafb4007b2906e17112a6edb0331675','hex'), decode('d19211aa8e5beb8097b31302de268f9d6f62d6be700d169afabd476b82f9da33','hex')),
  (8, decode('1ec594b89e81b67063a29a20ce383d82','hex'), decode('26df5627a3f40a25ea66c30899eeb6b85105f81d2525435b30438742485579ba','hex'));

-- office accounts: tax code + office code + their own password (different from the private one)
INSERT INTO office_accounts (user_id, office_code, role, password_salt, password_hash) VALUES
  (5, 'POL-4581', 'POLICE_OFFICER', decode('2b9df4f914746623ab616754a112736e','hex'), decode('9be276f003bf776146bcda802e1e19d1b3563af9c23442a0a9c69525d56b5612','hex')),
  (6, 'POL-7720', 'POLICE_OFFICER', decode('30202e65b0c9f1a2302bc6a707e82ff5','hex'), decode('4a43b710c9ee6044f9b3ff160248df891a70b0b31b6b47a344288e7a57c2beb2','hex')),
  (7, 'JDG-3001', 'JUDGE', decode('f17d8db282aa42d0f2427a81b5b77478','hex'), decode('dc34f5ab682683d00be496684f4f173ca3dfa83d9adc85e159192857e153795f','hex')),
  (8, 'ADM-2001', 'ADMINISTRATOR', decode('1a440cca8b00e63c27154a7bc6be714c','hex'), decode('9867017451f58e5fd8928c1942838128a1ba20d997eb3ebd5d83bdec4c67e729','hex'));

INSERT INTO speed_cameras (id) VALUES
  ('AVX-001'), ('AVX-002'), ('AVX-003'), ('AVX-004');

-- AVX-001 has a change scheduled in the future (limit 50 -> 70 from 2026-12-01): the past is never modified
INSERT INTO speed_camera_configurations (camera_id, valid_from, speed_limit, address, latitude, longitude) VALUES
  ('AVX-001', '2020-01-01 00:00:00+00:00', 50, 'Via Roma 1, Roma', 41.902783, 12.496366),
  ('AVX-001', '2026-12-01 00:00:00+00:00', 70, 'Via Roma 1, Roma', 41.902783, 12.496366),
  ('AVX-002', '2020-01-01 00:00:00+00:00', 70, 'Corso Buenos Aires 10, Milano', 45.464204, 9.19),
  ('AVX-003', '2020-01-01 00:00:00+00:00', 90, 'Via dei Fori Imperiali, Roma', 41.89021, 12.492231),
  ('AVX-004', '2020-01-01 00:00:00+00:00', 30, 'Via Dante 5, Milano', 45.46427, 9.18951);

INSERT INTO plate_ownerships (plate, owner_id, since) VALUES
  ('AB123CD', 1, '2024-01-01 00:00:00+00:00'),
  ('EF456GH', 2, '2024-01-01 00:00:00+00:00'),
  ('GH789IJ', 3, '2025-03-01 00:00:00+00:00'),
  ('KL012MN', 4, '2023-06-01 00:00:00+00:00'),
  ('XY999ZZ', 1, '2024-01-01 00:00:00+00:00'),
  ('XY999ZZ', 3, '2026-09-15 00:00:00+00:00');   -- XY999ZZ: sold by user 1 to user 3

INSERT INTO fines (id, owner_id, amount_cents, due_date, state, camera_id, plate, detected_speed, speed_limit,
                   detected_at, location_address, latitude, longitude, judge_id, ruling_reason, ruling_date) VALUES
  ('550e8400-e29b-41d4-a716-446655440000', 1, 33000, '2026-12-25', 'ISSUED', 'AVX-001', 'AB123CD', 68, 50, '2026-10-26 10:30:00+00:00', 'Via Roma 1, Roma', 41.902783, 12.496366, NULL, NULL, NULL),
  ('550e8400-e29b-41d4-a716-446655440001', 2, 30000, '2026-10-31', 'PAID', 'AVX-002', 'EF456GH', 85, 70, '2026-09-01 09:15:00+00:00', 'Corso Buenos Aires 10, Milano', 45.464204, 9.19, NULL, NULL, NULL),
  ('550e8400-e29b-41d4-a716-446655440002', 2, 50000, '2026-12-04', 'ISSUED', 'AVX-003', 'EF456GH', 125, 90, '2026-10-05 11:00:00+00:00', 'Via dei Fori Imperiali, Roma', 41.89021, 12.492231, NULL, NULL, NULL),
  ('550e8400-e29b-41d4-a716-446655440003', 3, 33000, '2026-12-11', 'PAID', 'AVX-004', 'GH789IJ', 48, 30, '2026-10-12 16:40:00+00:00', 'Via Dante 5, Milano', 45.46427, 9.18951, NULL, NULL, NULL),
  ('550e8400-e29b-41d4-a716-446655440004', 4, 37000, '2026-07-09', 'EXPIRED', 'AVX-001', 'KL012MN', 72, 50, '2026-05-10 08:30:00+00:00', 'Via Roma 1, Roma', 41.902783, 12.496366, NULL, NULL, NULL),
  ('550e8400-e29b-41d4-a716-446655440005', 4, 67000, '2026-07-31', 'CANCELLED', 'AVX-003', 'KL012MN', 142, 90, '2026-06-01 10:00:00+00:00', 'Via dei Fori Imperiali, Roma', 41.89021, 12.492231, 7, 'Detection error: camera calibration expired', '2026-07-20');

INSERT INTO fine_events (fine_id, event, occurred_at, author_id) VALUES
  ('550e8400-e29b-41d4-a716-446655440000', 'ISSUED', '2026-10-26 10:30:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440001', 'ISSUED', '2026-09-01 09:15:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440001', 'PAID', '2026-09-10 14:22:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440002', 'ISSUED', '2026-10-05 11:00:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440003', 'ISSUED', '2026-10-12 16:40:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440003', 'PAID', '2026-10-15 18:05:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440004', 'ISSUED', '2026-05-10 08:30:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440004', 'EXPIRED', '2026-07-10 00:00:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440005', 'ISSUED', '2026-06-01 10:00:00+00:00', NULL),
  ('550e8400-e29b-41d4-a716-446655440005', 'CANCELLED', '2026-07-20 15:30:00+00:00', 7);

-- Check query: every fine with its owner, the position and the camera configuration in force at the detection
SELECT f.id, u.full_name, f.plate, f.amount_cents / 100.0 AS amount_eur, f.state,
       f.detected_speed, f.speed_limit, f.location_address
FROM fines f
JOIN users u ON u.id = f.owner_id
JOIN speed_cameras c ON c.id = f.camera_id
ORDER BY f.detected_at;
