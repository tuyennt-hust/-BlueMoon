import React from "react";
import { ChakraProvider } from "@chakra-ui/react";
import { fireEvent, render, screen } from "@testing-library/react";
import "@testing-library/jest-dom";
import BillModal from "./BillModal";

beforeAll(() => {
  Object.defineProperty(window, "matchMedia", {
    writable: true,
    value: (query) => ({
      matches: false,
      media: query,
      onchange: null,
      addListener: () => {},
      removeListener: () => {},
      addEventListener: () => {},
      removeEventListener: () => {},
      dispatchEvent: () => false,
    }),
  });
});

function renderModal(props) {
  return render(
    <ChakraProvider>
      <BillModal isOpen={true} onClose={jest.fn()} onSubmit={jest.fn()} error={[]} {...props} />
    </ChakraProvider>
  );
}

test("create mode shows billingPeriod for periodic fees and switches to contribution fields", () => {
  renderModal({ mode: "create", userData: null });

  expect(screen.getByLabelText(/Kỳ thu/i)).toBeInTheDocument();
  expect(screen.queryByLabelText(/Mã đợt đóng góp/i)).not.toBeInTheDocument();

  const billTypeSelect = screen.getByDisplayValue("FIXED_COST");
  fireEvent.change(billTypeSelect, { target: { value: "CONTRIBUTION" } });

  expect(screen.queryByLabelText(/Kỳ thu/i)).not.toBeInTheDocument();
  expect(screen.getByLabelText(/Mã đợt đóng góp/i)).toBeInTheDocument();
  expect(screen.getByLabelText(/ID hộ tham gia/i)).toBeInTheDocument();
  expect(screen.getByRole("checkbox")).toBeInTheDocument();
});

test("edit mode locks apartmentNumber and disables billType for period/campaign bills", () => {
  renderModal({
    mode: "edit",
    userData: {
      id: 12,
      apartmentNumber: "A101",
      billType: "FIXED_COST",
      feeCode: "QL",
      billingPeriod: "2026-06",
      description: "QL T6",
      amount: 70000,
      dueDate: "2027-01-10",
    },
  });

  expect(screen.getByDisplayValue("A101")).toHaveAttribute("readonly");
  expect(screen.getByDisplayValue("FIXED_COST")).toBeDisabled();
});

test("view mode renders issued snapshot metadata without editing controls", () => {
  renderModal({
    mode: "view",
    userData: {
      id: 15,
      apartmentNumber: "A101",
      billType: "FIXED_COST",
      feeCode: "QL",
      billingPeriod: "2026-06",
      campaignId: null,
      householdId: 42,
      representativeResidentIdAtIssue: 7,
      status: "UNPAID",
      paymentMethod: "SEPAY",
      paymentReferenceCode: "RF1520260601080000",
      transactionId: "SEPAY-9001",
      description: "QL T6",
      amount: 70000,
      dueDate: "2027-01-10",
    },
  });

  const snapshotBox = screen.getByTestId("bill-snapshot-info");
  expect(snapshotBox).toHaveTextContent("Kỳ thu: 2026-06");
  expect(snapshotBox).toHaveTextContent("Mã phí: QL");
  expect(snapshotBox).toHaveTextContent("ID hộ chịu phí: 42");
  expect(snapshotBox).toHaveTextContent("ID đại diện lúc phát hành: 7");
  expect(snapshotBox).toHaveTextContent("Trạng thái: UNPAID");
  expect(snapshotBox).toHaveTextContent("Phương thức thanh toán: SEPAY");
  expect(snapshotBox).toHaveTextContent("Mã tham chiếu thanh toán: RF1520260601080000");
  expect(snapshotBox).toHaveTextContent("Mã giao dịch: SEPAY-9001");
  expect(screen.queryByRole("button", { name: /^Save$/i })).not.toBeInTheDocument();
});

test("edit mode locks fields and hides Save when bill is already PAID or has a transaction", () => {
  renderModal({
    mode: "edit",
    userData: {
      id: 20,
      apartmentNumber: "A101",
      billType: "FIXED_COST",
      status: "PAID",
      description: "QL T6",
      amount: 70000,
      dueDate: "2027-01-10",
    },
  });

  expect(screen.getByRole("alert")).toHaveTextContent(
    /Hóa đơn đã thanh toán, đã hủy hoặc đã phát sinh giao dịch nên không thể chỉnh sửa/i
  );
  expect(screen.queryByRole("button", { name: /^Save$/i })).not.toBeInTheDocument();
  expect(screen.getByDisplayValue("QL T6")).toHaveAttribute("readonly");
  expect(screen.getByDisplayValue("70000")).toHaveAttribute("readonly");
});

test("edit mode also locks CANCELLED bills", () => {
  renderModal({
    mode: "edit",
    userData: {
      id: 21,
      apartmentNumber: "A101",
      billType: "FIXED_COST",
      status: "CANCELLED",
      description: "QL đã hủy",
      amount: 70000,
      dueDate: "2027-01-10",
    },
  });

  expect(screen.getByRole("alert")).toHaveTextContent(
    /Hóa đơn đã thanh toán, đã hủy hoặc đã phát sinh giao dịch nên không thể chỉnh sửa/i
  );
  expect(screen.queryByRole("button", { name: /^Save$/i })).not.toBeInTheDocument();
});
