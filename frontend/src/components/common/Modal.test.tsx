import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { Modal } from "./Modal";

describe("Modal", () => {
  afterEach(() => {
    cleanup();
  });
  it("renders nothing when closed", () => {
    render(
      <Modal open={false} title="Test Modal" closeLabel="Close" onClose={vi.fn()}>
        <p>Body</p>
      </Modal>,
    );
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("renders accessible dialog with title, body, footer, and closes via button/Escape/backdrop", () => {
    const onClose = vi.fn();
    render(
      <Modal
        open
        title="Test Modal"
        closeLabel="Close"
        onClose={onClose}
        footer={<button type="button">OK</button>}
      >
        <p>Body content</p>
      </Modal>,
    );

    const dialog = screen.getByRole("dialog", { name: "Test Modal" });
    expect(dialog).toHaveAttribute("aria-modal", "true");
    expect(screen.getByText("Body content")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "OK" })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Close" }));
    expect(onClose).toHaveBeenCalledTimes(1);

    fireEvent.keyDown(document, { key: "Escape" });
    expect(onClose).toHaveBeenCalledTimes(2);

    fireEvent.click(dialog);
    expect(onClose).toHaveBeenCalledTimes(3);
  });

  it("ignores Escape, backdrop click, and disables close button when busy", () => {
    const onClose = vi.fn();
    render(
      <Modal open busy title="Busy Modal" closeLabel="Close" onClose={onClose}>
        <p>Working...</p>
      </Modal>,
    );

    const dialog = screen.getByRole("dialog", { name: "Busy Modal" });
    expect(screen.getByRole("button", { name: "Close" })).toBeDisabled();

    fireEvent.keyDown(document, { key: "Escape" });
    fireEvent.click(dialog);
    expect(onClose).not.toHaveBeenCalled();
  });
});
