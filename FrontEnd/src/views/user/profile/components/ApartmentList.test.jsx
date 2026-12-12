import { ChakraProvider } from "@chakra-ui/react";
import "@testing-library/jest-dom";
import { fireEvent, render, screen } from "@testing-library/react";
import ApartmentList from "./ApartmentList";

const originalFetch = global.fetch;

beforeEach(() => {
  localStorage.setItem("token", "fixture-token");
  global.fetch = jest.fn();
});

afterEach(() => {
  localStorage.clear();
  global.fetch = originalFetch;
});

function renderProfile() {
  render(<ChakraProvider><ApartmentList /></ChakraProvider>);
}

test("shows the current apartment from the scoped details API and opens its details", async () => {
  global.fetch.mockImplementation(async (url) => ({
    ok: true,
    json: async () => url.endsWith("/api/user/apartment-detail")
      ? { apartment: { apartmentNumber: "A-102" }, residents: [], bills: [] }
      : { resident: { apartmentNumbers: ["A-101"] } },
  }));
  renderProfile();

  expect(await screen.findByText("Apartment: A-102")).toBeInTheDocument();
  expect(screen.queryByText("Apartment: A-101")).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: "View Details" }));
  expect(await screen.findByRole("dialog")).toBeInTheDocument();
});

test("shows a permission message when the scoped details API returns a bodyless 403", async () => {
  global.fetch.mockResolvedValue({ ok: false, status: 403, json: async () => { throw new SyntaxError(); } });
  renderProfile();

  expect(await screen.findByText("Bạn chưa có căn hộ được cấp quyền xem.")).toBeInTheDocument();
  expect(screen.queryByRole("button", { name: "View Details" })).not.toBeInTheDocument();
});

test("shows only the household member fields returned by the scoped API", async () => {
  global.fetch.mockResolvedValue({
    ok: true,
    json: async () => ({
      apartment: { apartmentNumber: "A-102" },
      residents: [{ id: 9, fullName: "Cư dân mẫu", householdRole: "HEAD", presenceStatus: "TAMVANG" }],
      bills: [],
    }),
  });
  renderProfile();

  fireEvent.click(await screen.findByRole("button", { name: "View Residents" }));
  expect(await screen.findByText("Cư dân mẫu")).toBeInTheDocument();
  expect(screen.getByText("Chủ hộ")).toBeInTheDocument();
  expect(screen.getByText("Tạm vắng")).toBeInTheDocument();
  expect(screen.queryByRole("columnheader", { name: "Email" })).not.toBeInTheDocument();
  expect(screen.queryByRole("columnheader", { name: "Phone" })).not.toBeInTheDocument();
});
