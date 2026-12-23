-- ============================================================================
-- SPIKES & CURLS UNISEX HAIR SALON — REAL DATA SEED (seed.sql)
-- Strictly uses verified salon info from assets/js/data.js (no invented prices)
-- ============================================================================

-- 1. SALON PROFILE (Replace test_phone with your testing mobile number!)
INSERT INTO public.salons (
  id, name, tagline, address, open_time_weekday, open_time_sun, close_time,
  closed_day, buffer_minutes, owner_phone, test_phone, test_mode
) VALUES (
  'spikes-n-curls-nashik',
  'Spikes & Curls Unisex Hair Salon',
  '10+ Years of Precision Hair Styling, Skin Care & Bridal Artistry in Nashik',
  'Shop No. 7, Space Voyager Apt, Patil Lane 4, Patil Colony, Canada Corner, Nashik, Maharashtra 422005',
  '10:00',
  '10:00',
  '21:00',
  NULL, -- Open all 7 days (Mon-Sun)
  5,
  '7773877781',
  '9800000000', -- REPLACE WITH YOUR TESTING PHONE NUMBER
  TRUE
)
ON CONFLICT (id) DO UPDATE SET
  name = EXCLUDED.name,
  tagline = EXCLUDED.tagline,
  address = EXCLUDED.address;

-- 2. STYLISTS / STAFF (From Spikes & Curls real team)
INSERT INTO public.stylists (id, salon_id, name, role, specialty, active, shift_start, shift_end, lunch_start, lunch_end, leave_date) VALUES
  ('st-darshan', 'spikes-n-curls-nashik', 'Darshan More', 'Founder & Master Stylist', 'Precision Haircuts, Face-Shape Styling & Makeovers', TRUE, '10:00', '21:00', '13:30', '14:15', NULL),
  ('st-hema', 'spikes-n-curls-nashik', 'Hema', 'Senior Hair & Color Specialist', 'Keratin, Highlights & Bridal Transformations', TRUE, '10:00', '21:00', '14:00', '14:45', NULL),
  ('st-joy', 'spikes-n-curls-nashik', 'Joy', 'Master Stylist', 'Trendy Cuts, Beard Styling & Hair Treatments', TRUE, '10:00', '21:00', '13:30', '14:15', NULL),
  ('st-aarti', 'spikes-n-curls-nashik', 'Aarti', 'Senior Stylist & Beauty Expert', 'Hair Spa, Facials & Women''s Styling', TRUE, '10:00', '21:00', '14:00', '14:45', NULL)
ON CONFLICT (id) DO NOTHING;

-- 3. SERVICES (All verified services & prices from Spikes & Curls data.js)
INSERT INTO public.services (id, salon_id, category, sub_category, name, duration_minutes, price_display, active, sort_order) VALUES
  -- MEN'S SERVICES
  ('m-wash', 'spikes-n-curls-nashik', 'mens', 'Shampoo', 'Normal Wash (Men)', 15, '₹50/-', TRUE, 1),
  ('m-blast', 'spikes-n-curls-nashik', 'mens', 'Shampoo', 'Wash, Conditioning & Blast Dry', 20, '₹100/-', TRUE, 2),
  ('m-cut-wash', 'spikes-n-curls-nashik', 'mens', 'Hair Cut', 'Men''s Hair Cut + Wash', 30, '₹120/-', TRUE, 3),
  ('m-deep-cut', 'spikes-n-curls-nashik', 'mens', 'Hair Cut', 'Deep Conditioning + Hair Cut', 40, '₹150/-', TRUE, 4),
  ('m-iron', 'spikes-n-curls-nashik', 'mens', 'Hair Cut', 'Ironing (S / M)', 30, '₹200 / ₹300/-', TRUE, 5),
  ('m-beard', 'spikes-n-curls-nashik', 'mens', 'Beard', 'Signature Beard Styling', 20, '₹80/-', TRUE, 6),
  ('m-beard-trim', 'spikes-n-curls-nashik', 'mens', 'Beard', 'Beard Trimming', 15, '₹50/-', TRUE, 7),
  ('m-beard-color', 'spikes-n-curls-nashik', 'mens', 'Beard', 'Beard Color', 25, '₹150/-', TRUE, 8),
  ('m-beard-spa', 'spikes-n-curls-nashik', 'mens', 'Beard', 'Signature Beard Spa', 30, '₹350/-', TRUE, 9),
  ('m-gcolor', 'spikes-n-curls-nashik', 'mens', 'Color & Highlight', 'Global Hair Color (Men)', 45, '₹600/- Onwards', TRUE, 10),
  ('m-gcolor-af', 'spikes-n-curls-nashik', 'mens', 'Color & Highlight', 'Global Hair Color [Ammonia Free]', 45, '₹700/- Onwards', TRUE, 11),
  ('m-root', 'spikes-n-curls-nashik', 'mens', 'Color & Highlight', 'Root Touch-Up (Up to 2 Inch)', 40, '₹500/- Onwards', TRUE, 12),
  ('m-root-af', 'spikes-n-curls-nashik', 'mens', 'Color & Highlight', 'Root Touch-Up [Ammonia Free]', 40, '₹650/- Onwards', TRUE, 13),
  ('m-highlight', 'spikes-n-curls-nashik', 'mens', 'Color & Highlight', 'Highlight (R / Fashion Shade) [Per Chunk]', 45, '₹500/- Onwards', TRUE, 14),
  ('m-combo-spa', 'spikes-n-curls-nashik', 'mens', 'Cut & Color Combos', 'Haircut + Wash + Hair Spa Combo', 60, '₹600/-', TRUE, 15),
  ('m-combo-color', 'spikes-n-curls-nashik', 'mens', 'Cut & Color Combos', 'Haircut + Hair Color Combo', 60, '₹600/-', TRUE, 16),
  ('m-combo-af', 'spikes-n-curls-nashik', 'mens', 'Cut & Color Combos', 'Haircut + Hair Color [Ammonia Free]', 60, '₹700/-', TRUE, 17),
  ('m-combo-groom', 'spikes-n-curls-nashik', 'mens', 'Cut & Color Combos', 'Hair Cut + Beard Trim + Facial', 75, '₹1,000/-', TRUE, 18),
  ('m-hm-coco', 'spikes-n-curls-nashik', 'mens', 'Head Massage', 'Classic Coconut Oil Head Massage (20–30 min)', 30, '₹300/-', TRUE, 19),
  ('m-hm-almond', 'spikes-n-curls-nashik', 'mens', 'Head Massage', 'Almond Oil Head Massage (20–30 min)', 30, '₹350/-', TRUE, 20),
  ('m-spa', 'spikes-n-curls-nashik', 'mens', 'Hair Spa', 'Hair Spa (Men)', 45, '₹550/- Onwards', TRUE, 21),
  ('m-spa-frizzy', 'spikes-n-curls-nashik', 'mens', 'Hair Spa', 'Dry & Frizzy Hair Spa (Men)', 45, '₹700/- Onwards', TRUE, 22),
  ('m-spa-chem', 'spikes-n-curls-nashik', 'mens', 'Hair Spa', 'Chemically Treated Hair Spa (Men)', 45, '₹700/- Onwards', TRUE, 23),
  ('m-tr-fall', 'spikes-n-curls-nashik', 'mens', 'Hair Treatment', 'Anti Hair Fall Treatment', 45, '₹850/- Onwards', TRUE, 24),
  ('m-tr-dandruff', 'spikes-n-curls-nashik', 'mens', 'Hair Treatment', 'Anti Dandruff Treatment', 45, '₹950/- Onwards', TRUE, 25),
  ('m-tr-smooth', 'spikes-n-curls-nashik', 'mens', 'Hair Treatment', 'Smoothing Treatment', 120, '₹2,000/- Onwards', TRUE, 26),
  ('m-tr-keratin', 'spikes-n-curls-nashik', 'mens', 'Hair Treatment', 'Keratin Treatment', 120, '₹1,500/- Onwards', TRUE, 27),
  ('m-tr-nano', 'spikes-n-curls-nashik', 'mens', 'Hair Treatment', 'Nanoplastia Treatment', 150, '₹2,500/- Onwards', TRUE, 28),

  -- WOMEN'S SERVICES
  ('w-wash', 'spikes-n-curls-nashik', 'womens', 'Shampoo', 'Normal Wash (Women)', 20, '₹100/-', TRUE, 29),
  ('w-blast', 'spikes-n-curls-nashik', 'womens', 'Shampoo', 'Wash, Conditioning & Blast Dry', 25, '₹150/-', TRUE, 30),
  ('w-blow', 'spikes-n-curls-nashik', 'womens', 'Shampoo', 'Wash, Conditioning & Blow Dry', 40, '₹200/-', TRUE, 31),
  ('w-cut', 'spikes-n-curls-nashik', 'womens', 'Hair Cut', 'Women''s Hair Cut', 40, '₹200/-', TRUE, 32),
  ('w-cut-wash', 'spikes-n-curls-nashik', 'womens', 'Hair Cut', 'Hair Cut + Wash (Women)', 45, '₹200/-', TRUE, 33),
  ('w-cut-cond', 'spikes-n-curls-nashik', 'womens', 'Hair Cut', 'Hair Cut + Wash + Conditioning', 50, '₹250/-', TRUE, 34),
  ('w-bob', 'spikes-n-curls-nashik', 'womens', 'Hair Cut', 'Bob Hair Cut (S / L)', 45, '₹350/-', TRUE, 35),
  ('w-lob', 'spikes-n-curls-nashik', 'womens', 'Hair Cut', 'Lob Hair Cut', 45, '₹350/-', TRUE, 36),
  ('w-blowbar', 'spikes-n-curls-nashik', 'womens', 'Blow Bar', 'Classic Blow Dry', 35, '₹200 / ₹250/-', TRUE, 37),
  ('w-curls', 'spikes-n-curls-nashik', 'womens', 'Blow Bar', 'Curls — In & Out', 40, '₹200 / ₹250/-', TRUE, 38),
  ('w-iron', 'spikes-n-curls-nashik', 'womens', 'Blow Bar', 'Hair Ironing', 40, '₹250 / ₹300/-', TRUE, 39),
  ('w-tongs', 'spikes-n-curls-nashik', 'womens', 'Blow Bar', 'Tongs Styling', 45, '₹350 / ₹450/-', TRUE, 40),
  ('w-hm-coco', 'spikes-n-curls-nashik', 'womens', 'Head Massage', 'Classic Coconut Oil Head Massage (30 min)', 30, '₹300/-', TRUE, 41),
  ('w-hm-almond', 'spikes-n-curls-nashik', 'womens', 'Head Massage', 'Almond Oil Head Massage (30 min)', 30, '₹350/-', TRUE, 42),
  ('w-spa', 'spikes-n-curls-nashik', 'womens', 'Hair Spa', 'Women''s Hair Spa', 60, '₹1,500/- Onwards', TRUE, 43),
  ('w-spa-frizzy', 'spikes-n-curls-nashik', 'womens', 'Hair Spa', 'Dry & Frizzy Hair Spa (Women)', 60, '₹1,700/- Onwards', TRUE, 44),
  ('w-spa-chem', 'spikes-n-curls-nashik', 'womens', 'Hair Spa', 'Chemically Treated Hair Spa (Women)', 60, '₹1,700/- Onwards', TRUE, 45),
  ('w-tr-fall', 'spikes-n-curls-nashik', 'womens', 'Hair Treatment', 'Anti Hair Fall Treatment (Women)', 60, '₹2,000/- Onwards', TRUE, 46),
  ('w-tr-dandruff', 'spikes-n-curls-nashik', 'womens', 'Hair Treatment', 'Anti Dandruff Treatment (Women)', 60, '₹2,000/- Onwards', TRUE, 47),
  ('w-mani', 'spikes-n-curls-nashik', 'womens', 'Manicure & Pedicure', 'Manicure', 40, '₹750/-', TRUE, 48),
  ('w-pedi', 'spikes-n-curls-nashik', 'womens', 'Manicure & Pedicure', 'Pedicure', 45, '₹750/-', TRUE, 49),
  ('w-manipedi-w', 'spikes-n-curls-nashik', 'womens', 'Manicure & Pedicure', 'Whitening Manicure & Pedicure', 75, '₹1,500/-', TRUE, 50),

  -- SKIN & FACIALS
  ('s-cu-norm', 'spikes-n-curls-nashik', 'skin', 'Clean Up (30 Min)', 'Normal Clean Up', 30, '₹550/-', TRUE, 51),
  ('s-cu-fruit', 'spikes-n-curls-nashik', 'skin', 'Clean Up (30 Min)', 'Fruit Clean Up', 30, '₹750/-', TRUE, 52),
  ('s-cu-lotus', 'spikes-n-curls-nashik', 'skin', 'Clean Up (30 Min)', 'Lotus Clean Up', 30, '₹1,000/-', TRUE, 53),
  ('s-cu-dtan', 'spikes-n-curls-nashik', 'skin', 'Clean Up (30 Min)', 'D-Tan Clean Up', 30, '₹1,350/-', TRUE, 54),
  ('s-cu-white', 'spikes-n-curls-nashik', 'skin', 'Clean Up (30 Min)', 'Whitening Clean Up', 30, '₹1,550/-', TRUE, 55),
  ('s-cu-o3', 'spikes-n-curls-nashik', 'skin', 'Clean Up (30 Min)', 'O3+ Clean Up', 35, '₹2,000/-', TRUE, 56),
  ('s-fac-norm', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Normal Facial', 45, '₹850/-', TRUE, 57),
  ('s-fac-fruit', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Fruit Facial', 45, '₹1,000/-', TRUE, 58),
  ('s-fac-vlcc', 'spikes-n-curls-nashik', 'skin', 'Facials', 'VLCC Facial', 50, '₹1,200/-', TRUE, 59),
  ('s-fac-dtan', 'spikes-n-curls-nashik', 'skin', 'Facials', 'D-Tan Facial', 50, '₹1,850/-', TRUE, 60),
  ('s-fac-gold', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Gold Facial', 60, '₹2,000/-', TRUE, 61),
  ('s-fac-diamond', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Diamond Facial', 60, '₹2,500/-', TRUE, 62),
  ('s-fac-o3', 'spikes-n-curls-nashik', 'skin', 'Facials', 'O3+ Facial', 60, '₹3,000/-', TRUE, 63),
  ('s-fac-pimple', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Pimple Treatment', 45, '₹1,500/-', TRUE, 64),
  ('s-fac-o3pimple', 'spikes-n-curls-nashik', 'skin', 'Facials', 'O3+ Pimple Treatment', 60, '₹3,200/-', TRUE, 65),
  ('s-fac-wrinkle', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Wrinkle Free Treatment', 60, '₹2,500/-', TRUE, 66),
  ('s-fac-age', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Age & Skin Treatment', 60, '₹3,500/-', TRUE, 67),
  ('s-fac-white', 'spikes-n-curls-nashik', 'skin', 'Facials', 'Whitening Treatment', 60, '₹2,000/-', TRUE, 68),
  ('s-fac-o3white', 'spikes-n-curls-nashik', 'skin', 'Facials', 'O3+ Whitening & Brightening Treatment', 60, '₹3,500/-', TRUE, 69),
  ('s-bl-face', 'spikes-n-curls-nashik', 'skin', 'Bleach & D-Tan', 'Face & Neck Bleach', 20, '₹350/-', TRUE, 70),
  ('s-bl-o3', 'spikes-n-curls-nashik', 'skin', 'Bleach & D-Tan', 'O3+ Bleach Face', 25, '₹500/-', TRUE, 71),
  ('s-bl-dtan', 'spikes-n-curls-nashik', 'skin', 'Bleach & D-Tan', 'D-Tan Pack', 25, '₹350/-', TRUE, 72),
  ('s-bl-full', 'spikes-n-curls-nashik', 'skin', 'Bleach & D-Tan', 'Full Body Bleach / Full Body D-Tan', 60, '₹2,000/-', TRUE, 73),
  ('s-body-msg', 'spikes-n-curls-nashik', 'skin', 'Body Spa', 'Body Massage', 60, '₹2,000/-', TRUE, 74),
  ('s-body-pol', 'spikes-n-curls-nashik', 'skin', 'Body Spa', 'Body Polishing', 90, '₹4,500/-', TRUE, 75),

  -- MAKEUP & MEHANDI
  ('mk-eye', 'spikes-n-curls-nashik', 'makeup', 'Party & Event Makeup', 'Make Up Eye & Lip', 25, '₹500/-', TRUE, 76),
  ('mk-exec', 'spikes-n-curls-nashik', 'makeup', 'Party & Event Makeup', 'Executive Make Up', 40, '₹1,000/-', TRUE, 77),
  ('mk-light', 'spikes-n-curls-nashik', 'makeup', 'Party & Event Makeup', 'Light Make Up', 45, '₹1,500/-', TRUE, 78),
  ('mk-krylon', 'spikes-n-curls-nashik', 'makeup', 'Party & Event Makeup', 'Party Make Up Krylon', 60, '₹2,000/-', TRUE, 79),
  ('mk-hd', 'spikes-n-curls-nashik', 'makeup', 'Senior Artist Makeup', 'HD Make Up (Senior Artist)', 75, '₹4,500/-', TRUE, 80),
  ('mk-mac', 'spikes-n-curls-nashik', 'makeup', 'Senior Artist Makeup', 'MAC Make Up (Senior Artist)', 75, '₹5,000/-', TRUE, 81),
  ('mk-out', 'spikes-n-curls-nashik', 'makeup', 'Senior Artist Makeup', 'Outdoor Bridal Make Up', 120, '₹7,000/-', TRUE, 82),
  ('mk-air', 'spikes-n-curls-nashik', 'makeup', 'Senior Artist Makeup', 'Air Brush Bridal Make Up', 120, '₹8,000/-', TRUE, 83),
  ('mk-bridal', 'spikes-n-curls-nashik', 'makeup', 'Bridal & Saree', 'Bridal Make Up (In-Studio)', 90, '₹3,500/-', TRUE, 84),
  ('mk-hairdo', 'spikes-n-curls-nashik', 'makeup', 'Bridal & Saree', 'Bridal / Party Hair Do', 45, '₹1,200/-', TRUE, 85),
  ('mk-saree', 'spikes-n-curls-nashik', 'makeup', 'Bridal & Saree', 'Saree Draping', 20, '₹250/-', TRUE, 86),
  ('mk-meh-arabic', 'spikes-n-curls-nashik', 'makeup', 'Mehandi', 'Arabic Mehandi', 45, '₹1,000/-', TRUE, 87),
  ('mk-meh-bridal', 'spikes-n-curls-nashik', 'makeup', 'Mehandi', 'Bridal Mehandi', 120, '₹3,000/-', TRUE, 88),

  -- BRIDAL PACKAGES
  ('bp-1', 'spikes-n-curls-nashik', 'bridal', 'Bridal Packages', 'Bridal Package 1 (Essential)', 180, '₹11,000/-', TRUE, 89),
  ('bp-2', 'spikes-n-curls-nashik', 'bridal', 'Bridal Packages', 'Bridal Package 2 (Classic)', 210, '₹18,000/-', TRUE, 90),
  ('bp-3', 'spikes-n-curls-nashik', 'bridal', 'Bridal Packages', 'Bridal Package 3 (Luxury O3+)', 240, '₹21,000/-', TRUE, 91),
  ('bp-4', 'spikes-n-curls-nashik', 'bridal', 'Bridal Packages', 'Bridal Package 4 (Royal Signature)', 270, '₹30,000/-', TRUE, 92)
ON CONFLICT (id) DO UPDATE SET
  price_display = EXCLUDED.price_display,
  duration_minutes = EXCLUDED.duration_minutes;
