-- M5 (Nethmini): details of the assigned courier shown on the tracking page.
-- Nullable so existing couriers stay valid; the tracking page falls back to a default avatar
-- and simply leaves out a missing model or colour.
ALTER TABLE courier_profiles
    ADD COLUMN IF NOT EXISTS profile_photo_url VARCHAR(500),
    ADD COLUMN IF NOT EXISTS vehicle_model     VARCHAR(60),
    ADD COLUMN IF NOT EXISTS vehicle_color     VARCHAR(30);
