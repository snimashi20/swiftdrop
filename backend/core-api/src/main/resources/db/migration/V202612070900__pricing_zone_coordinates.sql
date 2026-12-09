-- Add latitude/longitude to zones for Haversine-based border counting
ALTER TABLE zones ADD COLUMN IF NOT EXISTS latitude DOUBLE PRECISION;
ALTER TABLE zones ADD COLUMN IF NOT EXISTS longitude DOUBLE PRECISION;

-- Populate accurate coordinates (district capitals) verified against Wikipedia/Google Maps
UPDATE zones SET latitude = 6.9271,  longitude = 79.8612 WHERE district = 'Colombo';
UPDATE zones SET latitude = 7.0840,  longitude = 80.0098 WHERE district = 'Gampaha';
UPDATE zones SET latitude = 6.5854,  longitude = 79.9607 WHERE district = 'Kalutara';
UPDATE zones SET latitude = 6.0535,  longitude = 80.2210 WHERE district = 'Galle';
UPDATE zones SET latitude = 5.9485,  longitude = 80.5353 WHERE district = 'Matara';
UPDATE zones SET latitude = 6.1246,  longitude = 81.1185 WHERE district = 'Hambantota';
UPDATE zones SET latitude = 7.2906,  longitude = 80.6337 WHERE district = 'Kandy';
UPDATE zones SET latitude = 7.4675,  longitude = 80.6234 WHERE district = 'Matale';
UPDATE zones SET latitude = 6.9497,  longitude = 80.7891 WHERE district = 'Nuwara Eliya';
UPDATE zones SET latitude = 7.2513,  longitude = 80.3464 WHERE district = 'Kegalle';
UPDATE zones SET latitude = 6.6828,  longitude = 80.3992 WHERE district = 'Ratnapura';
UPDATE zones SET latitude = 7.4863,  longitude = 80.3623 WHERE district = 'Kurunegala';
UPDATE zones SET latitude = 8.0362,  longitude = 79.8283 WHERE district = 'Puttalam';
UPDATE zones SET latitude = 8.3114,  longitude = 80.4037 WHERE district = 'Anuradhapura';
UPDATE zones SET latitude = 7.9403,  longitude = 81.0000 WHERE district = 'Polonnaruwa';
UPDATE zones SET latitude = 6.9895,  longitude = 81.0557 WHERE district = 'Badulla';
UPDATE zones SET latitude = 6.8728,  longitude = 81.3486 WHERE district = 'Monaragala';
UPDATE zones SET latitude = 7.2975,  longitude = 81.6747 WHERE district = 'Ampara';
UPDATE zones SET latitude = 7.7102,  longitude = 81.6924 WHERE district = 'Batticaloa';
UPDATE zones SET latitude = 8.5874,  longitude = 81.2152 WHERE district = 'Trincomalee';
UPDATE zones SET latitude = 9.6615,  longitude = 80.0255 WHERE district = 'Jaffna';
UPDATE zones SET latitude = 9.3803,  longitude = 80.3770 WHERE district = 'Kilinochchi';
UPDATE zones SET latitude = 8.9810,  longitude = 80.0611 WHERE district = 'Mannar';
UPDATE zones SET latitude = 8.7514,  longitude = 80.4971 WHERE district = 'Vavuniya';
UPDATE zones SET latitude = 9.2673,  longitude = 80.8140 WHERE district = 'Mullaitivu';
