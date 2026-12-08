# Courier details on the tracking page (M5 addition)

## What it does
| Parcel state | Public page `/track/{no}` | Owner page `/parcels/{no}` (customer) |
| --- | --- | --- |
| No courier assigned (CREATED) | "Courier isn't assigned yet" card | same |
| Courier assigned, still CREATED | Card: name, photo, vehicle, masked plate, "on the way to pick up" | + full plate, **Call button** |
| PICKED_UP / IN_TRANSIT / OUT_FOR_DELIVERY | Card: name, photo, vehicle, masked plate | + full plate, **Call button** |
| DELIVERED / FAILED | One line: "Delivered by Kasun P." | same, no Call button, no phone |
| CANCELLED | Nothing | Nothing |

Privacy rules: the phone number is only in `GET /api/v1/parcels/{trackingNumber}/courier`
(customer role, must own the parcel, otherwise 404). It is never in the public response or the
WebSocket message. The public plate is masked (`BCD-48••`) and the name is first name + initial.

## API
- `GET /api/v1/tracking/{no}` now has a nullable `courier` field (`CourierPublicInfo`).
- `GET /api/v1/parcels/{no}/courier` (CUSTOMER, owner) -> `OwnerCourierResponse` or 204.
- `GET /api/v1/tracking/courier-photos/{file}` public photo file.
- `POST /api/v1/courier/profile/photo` (multipart `file`), `DELETE .../photo`, `PUT .../vehicle` (COURIER).
- Migration `V202612081000__nethmini_courier_public_profile.sql`: `profile_photo_url`, `vehicle_model`, `vehicle_color`.

## Live updates
The WebSocket message is unchanged (tracking number, status, time). Assigning a courier does not change
the status, so no message is sent for it. The page therefore reloads the tracking data after every
WebSocket message and every 30 seconds while the parcel is not DELIVERED or CANCELLED.

## Test cases (add to the Section 7.3 table)
| Module | Test Scenario | ID | Test Case | Severity | Expected Result | Status |
| --- | --- | --- | --- | --- | --- | --- |
| Courier info | No courier | M5-24 | Public lookup of a parcel with no courier | High | `courier` is null; the page shows "Courier isn't assigned yet" | Pass |
| Courier info | Assigned at CREATED | M5-25 | Courier assigned while status is CREATED | Medium | Full card with "on the way to pick up", active = true | Pass |
| Courier info | Active statuses | M5-26 | PICKED_UP, IN_TRANSIT, OUT_FOR_DELIVERY with a courier | High | Full card: name, photo, vehicle, masked plate | Pass |
| Courier info | Finished statuses | M5-27 | DELIVERED and FAILED with a courier | Medium | Only the display name; no photo, vehicle or plate | Pass |
| Courier info | Cancelled | M5-28 | CANCELLED with a courier | Medium | No courier information | Pass |
| Courier info | Name and plate | M5-29 | "Kasun Perera", "Kasun", blank; plates "BCD-4821", "WP CAB-1234" | Medium | "Kasun P.", "Kasun", "Your courier"; last two characters masked | Pass |
| Privacy | Public courier fields | M5-30 | List the fields of CourierPublicInfo | High | No phone, surname or full plate field; fails if one is added | Pass |
| Privacy | Phone only for owner | M5-31 | List the fields of the public response and OwnerCourierResponse | High | Only OwnerCourierResponse has `phone` | Pass |
| Owner access | Owner sees phone | M5-32 | Owner requests the courier while PICKED_UP, and while CREATED with a courier | High | Phone, full plate and canCall = true | Pass |
| Owner access | Phone after delivery | M5-33 | Owner requests the courier at DELIVERED and FAILED | High | phone = null, canCall = false | Pass |
| Owner access | Other customer | M5-34 | Another customer, a null user, an unknown and a malformed number | High | 404 Not Found; a malformed number never queries the database | Pass |
| Owner access | Role rule | M5-35 | Read the PreAuthorize rule of the endpoint | High | `hasRole('CUSTOMER')` | Pass |
| Courier profile | Photo and vehicle | M5-36 | Upload, remove a photo; save vehicle model/colour with blanks | Medium | URL stored or cleared; values trimmed, blank becomes null; unknown profile gives 404 | Pass |
| Frontend | Card modes | M5-37 | Card mode for every status with and without a courier | High | unassigned / active / finished / hidden as in the table above | Pass |
| Frontend | Call button | M5-38 | Render the card on the public page and the owner page | High | No Call link or phone on the public page; `tel:` link only for the owner when canCall | Pass |

## Section 8.5 additions
- **Courier details on tracking.** Added the courier card to the public and owner tracking pages: a "Courier isn't assigned yet" placeholder, then name, photo, vehicle and masked plate once a courier is assigned, and a Call button only for the parcel's owner. The phone number is returned only by the owner-only endpoint `GET /api/v1/parcels/{trackingNumber}/courier` and never appears in the public response or the WebSocket message. Added the migration `V202612081000__nethmini_courier_public_profile.sql`, the courier photo and vehicle-details endpoints, and the matching fields on the courier profile page.
- **Testing.** Added 35 backend and 22 frontend tests for this feature (M5-24 to M5-38).
