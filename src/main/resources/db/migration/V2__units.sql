-- The units every project shares, as FlowMat's own migrations put them in.
INSERT INTO unit_master (unit_id, unit_code, unit_name, unit_type, base_unit_code, conversion_rate, active_yn) VALUES
    ('unit_ea', 'ea', 'Each', 'count', NULL, 1.00000000, 'Y'),
    ('unit_kg', 'kg', 'Kilogram', 'mass', NULL, 1.00000000, 'Y'),
    ('unit_g', 'g', 'Gram', 'mass', 'kg', 0.00100000, 'Y'),
    ('unit_t', 't', 'Tonne', 'mass', 'kg', 1000.00000000, 'Y'),
    ('unit_l', 'l', 'Litre', 'volume', NULL, 1.00000000, 'Y'),
    ('unit_ml', 'ml', 'Millilitre', 'volume', 'l', 0.00100000, 'Y'),
    ('unit_m', 'm', 'Metre', 'length', NULL, 1.00000000, 'Y'),
    ('unit_cm', 'cm', 'Centimetre', 'length', 'm', 0.01000000, 'Y'),
    ('unit_mm', 'mm', 'Millimetre', 'length', 'm', 0.00100000, 'Y');
