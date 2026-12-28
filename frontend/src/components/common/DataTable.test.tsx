import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import type { RowSelectionState } from "@tanstack/react-table";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { setAppLanguage } from "../../i18n";
import { Checkbox } from "../ui/Checkbox";
import { DataTable, type DataTableColumnDef } from "./DataTable";

interface SampleRow {
  id: number;
  name: string;
  email: string;
}

const ROWS: SampleRow[] = [
  { id: 1, name: "Alice", email: "alice@example.com" },
  { id: 2, name: "Bob", email: "bob@example.com" },
];

const COLUMNS: DataTableColumnDef<SampleRow>[] = [
  {
    id: "select",
    header: ({ table }) => (
      <Checkbox
        aria-label="Select all"
        checked={table.getIsAllRowsSelected()}
        onChange={table.getToggleAllRowsSelectedHandler()}
      />
    ),
    cell: ({ row }) => (
      <Checkbox
        aria-label={`Select ${row.original.name}`}
        checked={row.getIsSelected()}
        onChange={row.getToggleSelectedHandler()}
      />
    ),
  },
  {
    accessorKey: "name",
    header: "Name",
  },
  {
    accessorKey: "email",
    header: "Email",
  },
];

const SORTABLE = new Set(["name", "email"]);

describe("DataTable", () => {
  afterEach(() => {
    cleanup();
  });

  beforeEach(async () => {
    await setAppLanguage("en");
  });

  it("renders loading and empty states", () => {
    const { rerender } = render(
      <DataTable<SampleRow> data={[]} columns={COLUMNS} getRowId={(r) => String(r.id)} isLoading />,
    );
    expect(screen.getByText("Loading...")).toBeInTheDocument();

    rerender(
      <DataTable<SampleRow>
        data={[]}
        columns={COLUMNS}
        getRowId={(r) => String(r.id)}
        isLoading={false}
      />,
    );
    expect(screen.getByText("No items found.")).toBeInTheDocument();
  });

  it("renders rows, sortable headers with aria-sort, selection, and pagination controls", () => {
    const onSortChange = vi.fn();
    const onSelectionChange = vi.fn();
    const onPageChange = vi.fn();
    const onSizeChange = vi.fn();
    const selection: RowSelectionState = { "1": true };

    render(
      <DataTable<SampleRow>
        data={ROWS}
        columns={COLUMNS}
        getRowId={(r) => String(r.id)}
        sortField="name"
        sortDirection="asc"
        sortableFields={SORTABLE}
        onSortChange={onSortChange}
        rowSelection={selection}
        onRowSelectionChange={onSelectionChange}
        enableRowSelection
        pagination={{
          page: 1,
          size: 10,
          totalElements: 20,
          totalPages: 2,
          onPageChange,
          allowedPageSizes: [5, 10, 20],
          onSizeChange,
        }}
      />,
    );

    expect(screen.getByText("Alice")).toBeInTheDocument();
    expect(screen.getByText("bob@example.com")).toBeInTheDocument();

    expect(screen.getByRole("columnheader", { name: /Name/ })).toHaveAttribute(
      "aria-sort",
      "ascending",
    );
    expect(screen.getByRole("columnheader", { name: /Email/ })).toHaveAttribute(
      "aria-sort",
      "none",
    );

    fireEvent.click(screen.getByRole("button", { name: "Sort by Email" }));
    expect(onSortChange).toHaveBeenCalledWith("email");

    expect(screen.getByLabelText("Select Alice")).toBeChecked();
    expect(screen.getByLabelText("Select Bob")).not.toBeChecked();
    fireEvent.click(screen.getByLabelText("Select Bob"));
    expect(onSelectionChange).toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText("Rows per page"), { target: { value: "20" } });
    expect(onSizeChange).toHaveBeenCalledWith(20);

    fireEvent.click(screen.getByRole("button", { name: "Next" }));
    expect(onPageChange).toHaveBeenCalledWith(2);
  });
});
