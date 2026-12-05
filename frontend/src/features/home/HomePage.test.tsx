import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { BrowserRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { HomePage } from "./HomePage";
import { useAuth } from "../auth/AuthContext";
import { getPublicCourierZones } from "../courier/api";
import { fetchQuote } from "../pricing/api/pricingApi";

vi.mock("../auth/AuthContext", () => ({ useAuth: vi.fn() }));
vi.mock("../courier/api", () => ({ getPublicCourierZones: vi.fn() }));
vi.mock("../pricing/api/pricingApi", () => ({ fetchQuote: vi.fn() }));

const mockNavigate = vi.fn();
vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom");
  return { ...actual, useNavigate: () => mockNavigate };
});

const renderPage = () =>
  render(
    <BrowserRouter>
      <HomePage />
    </BrowserRouter>
  );

describe("HomePage", () => {
  beforeEach(() => {
    vi.mocked(useAuth).mockReturnValue({ user: null } as ReturnType<typeof useAuth>);
    vi.mocked(getPublicCourierZones).mockResolvedValue([
      { id: 1, name: "Colombo Zone", district: "Colombo" },
      { id: 3, name: "Kandy Zone", district: "Kandy" },
    ]);
  });

  it("renders the hero and the signed-out calls to action", async () => {
    renderPage();

    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent(/Move the world/i);
    expect(screen.getByRole("link", { name: /get started/i })).toHaveAttribute("href", "/signup");
    expect(screen.getByRole("link", { name: /send a parcel/i })).toHaveAttribute(
      "href",
      "/parcels/start"
    );
  });

  it("lists the districts returned by the public zones endpoint", async () => {
    renderPage();
    await waitFor(() => expect(screen.getByText("Colombo")).toBeInTheDocument());
    expect(screen.getByText("Kandy")).toBeInTheDocument();
  });

  it("rejects a malformed tracking number instead of navigating", async () => {
    const user = userEvent.setup();
    renderPage();

    await user.type(screen.getByLabelText(/tracking number/i), "NOPE1");
    await user.click(screen.getByRole("button", { name: /^track$/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent(/SD7K2M9QX4LP/);
    expect(mockNavigate).not.toHaveBeenCalled();
  });

  it("navigates to the tracking page for a valid number", async () => {
    const user = userEvent.setup();
    renderPage();

    await user.type(screen.getByLabelText(/tracking number/i), "sd7k2m9qx4lp");
    await user.click(screen.getByRole("button", { name: /^track$/i }));

    expect(mockNavigate).toHaveBeenCalledWith("/track/SD7K2M9QX4LP");
  });

  it("quotes a rate from the public pricing endpoint", async () => {
    vi.mocked(fetchQuote).mockResolvedValue({
      fee: 850,
      pickupZone: "Colombo Zone",
      dropoffZone: "Kandy Zone",
      pickupZoneId: 1,
      dropoffZoneId: 3,
      interZone: true,
    });
    const user = userEvent.setup();
    renderPage();

    await user.click(screen.getByRole("tab", { name: /get a rate/i }));
    await user.click(screen.getByRole("button", { name: /calculate rate/i }));

    expect(await screen.findByText("Rs. 850.00")).toBeInTheDocument();
    expect(fetchQuote).toHaveBeenCalledWith({
      pickupDistrict: "Colombo",
      dropoffDistrict: "Kandy",
      size: "M",
      weightKg: 1,
    });
  });

  it("points a signed-in visitor at their dashboard", () => {
    vi.mocked(useAuth).mockReturnValue({
      user: { id: "1", name: "Sithmi", email: "s@example.com", role: "CUSTOMER", status: "ACTIVE" },
    } as ReturnType<typeof useAuth>);
    renderPage();

    expect(screen.getByRole("link", { name: /my dashboard/i })).toHaveAttribute("href", "/dashboard");
    expect(screen.queryByRole("link", { name: /get started/i })).not.toBeInTheDocument();
  });
});
