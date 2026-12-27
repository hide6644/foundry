import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { setAppLanguage } from "../../i18n";
import { Pagination } from "./Pagination";

describe("Pagination", () => {
  beforeEach(async () => {
    await setAppLanguage("en");
  });

  it("renders zero items summary without page links", () => {
    render(
      <Pagination
        page={1}
        size={5}
        totalElements={0}
        totalPages={0}
        onPageChange={vi.fn()}
      />,
    );
    expect(screen.getByText("No items found.")).toBeInTheDocument();
    expect(screen.queryByRole("navigation", { name: "Pagination" })).not.toBeInTheDocument();
  });

  it("renders 5-page window and disables prev buttons on first page", () => {
    const onPageChange = vi.fn();
    render(
      <Pagination
        page={1}
        size={5}
        totalElements={42}
        totalPages={9}
        onPageChange={onPageChange}
      />,
    );
    expect(screen.getByText("42 found, displaying 1 to 5.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "First" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Previous" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "5" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "6" })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Next" }));
    expect(onPageChange).toHaveBeenCalledWith(2);
  });
});
