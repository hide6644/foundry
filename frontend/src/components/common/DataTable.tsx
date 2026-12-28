import { useId } from "react";
import {
  rowSelectionFeature,
  tableFeatures,
  useTable,
  type CellData,
  type ColumnDef,
  type OnChangeFn,
  type RowData,
  type RowSelectionState,
} from "@tanstack/react-table";
import { ArrowDown, ArrowUp, ArrowUpDown } from "lucide-react";
import { useTranslation } from "react-i18next";
import type { SortDirection } from "../../hooks/useListQueryParams";
import { Label } from "../ui/Label";
import { Select } from "../ui/Select";
import { Pagination } from "./Pagination";

export interface DataTablePaginationProps {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  onPageChange: (nextPage: number) => void;
  allowedPageSizes?: readonly number[];
  onSizeChange?: (nextSize: number) => void;
}

const dataTableFeatures = tableFeatures({
  rowSelectionFeature,
});

export type DataTableFeatures = typeof dataTableFeatures;

export type DataTableColumnDef<T extends RowData, TValue extends CellData = CellData> = ColumnDef<
  DataTableFeatures,
  T,
  TValue
>;

export interface DataTableProps<T extends RowData> {
  data: T[];
  columns: DataTableColumnDef<T>[];
  getRowId: (row: T) => string;
  isLoading?: boolean;
  loadingMessage?: string;
  emptyMessage?: string;
  sortField?: string;
  sortDirection?: SortDirection;
  sortableFields?: ReadonlySet<string>;
  onSortChange?: (field: string) => void;
  rowSelection?: RowSelectionState;
  onRowSelectionChange?: OnChangeFn<RowSelectionState>;
  enableRowSelection?: boolean;
  pagination?: DataTablePaginationProps;
}

export function DataTable<T extends RowData>({
  data,
  columns,
  getRowId,
  isLoading = false,
  loadingMessage,
  emptyMessage,
  sortField,
  sortDirection,
  sortableFields,
  onSortChange,
  rowSelection,
  onRowSelectionChange,
  enableRowSelection = false,
  pagination,
}: DataTableProps<T>) {
  const { t } = useTranslation();
  const pageSizeSelectId = useId();

  const table = useTable({
    features: dataTableFeatures,
    data,
    columns,
    getRowId,
    state: rowSelection ? { rowSelection } : undefined,
    onRowSelectionChange,
    enableRowSelection,
  });

  const noRows = data.length === 0;

  return (
    <div className="space-y-4">
      <div className="overflow-x-auto rounded-md border border-slate-200">
        <table className="min-w-full divide-y divide-slate-200 text-sm">
          <thead className="bg-slate-50">
            {table.getHeaderGroups().map((headerGroup) => (
              <tr key={headerGroup.id}>
                {headerGroup.headers.map((header) => {
                  const isSortable = Boolean(sortableFields?.has(header.column.id) && onSortChange);
                  const isSorted = header.column.id === sortField;
                  const ariaSort = isSortable
                    ? isSorted
                      ? sortDirection === "asc"
                        ? "ascending"
                        : "descending"
                      : "none"
                    : undefined;
                  const rawHeader = header.column.columnDef.header;

                  return (
                    <th
                      key={header.id}
                      aria-sort={ariaSort}
                      className="px-4 py-2.5 text-left font-semibold text-slate-700"
                    >
                      {header.isPlaceholder ? null : isSortable && typeof rawHeader === "string" ? (
                        <button
                          type="button"
                          onClick={() => onSortChange?.(header.column.id)}
                          aria-label={t("paging.sortBy", { column: rawHeader })}
                          className="inline-flex items-center gap-1 font-semibold text-slate-700 hover:text-sky-700"
                        >
                          <span>{rawHeader}</span>
                          {isSorted ? (
                            sortDirection === "asc" ? (
                              <ArrowUp className="h-3.5 w-3.5 text-sky-700" aria-hidden="true" />
                            ) : (
                              <ArrowDown className="h-3.5 w-3.5 text-sky-700" aria-hidden="true" />
                            )
                          ) : (
                            <ArrowUpDown
                              className="h-3.5 w-3.5 text-slate-400"
                              aria-hidden="true"
                            />
                          )}
                        </button>
                      ) : (
                        <table.FlexRender header={header} />
                      )}
                    </th>
                  );
                })}
              </tr>
            ))}
          </thead>
          <tbody className="divide-y divide-slate-100 bg-white">
            {isLoading ? (
              <tr>
                <td colSpan={columns.length} className="px-4 py-6 text-center text-slate-500">
                  {loadingMessage ?? t("app.loading")}
                </td>
              </tr>
            ) : noRows ? (
              <tr>
                <td colSpan={columns.length} className="px-4 py-6 text-center text-slate-500">
                  {emptyMessage ?? t("paging.noItemsFound")}
                </td>
              </tr>
            ) : (
              table.getRowModel().rows.map((row) => (
                <tr key={row.id} className="hover:bg-slate-50">
                  {row.getAllCells().map((cell) => (
                    <td key={cell.id} className="px-4 py-2.5 text-slate-700">
                      <table.FlexRender cell={cell} />
                    </td>
                  ))}
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {pagination && (
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex-1">
            <Pagination
              page={pagination.page}
              size={pagination.size}
              totalElements={pagination.totalElements}
              totalPages={pagination.totalPages}
              onPageChange={pagination.onPageChange}
            />
          </div>
          {pagination.onSizeChange && pagination.allowedPageSizes && (
            <div className="flex items-center gap-2">
              <Label
                htmlFor={pageSizeSelectId}
                className="whitespace-nowrap text-xs text-slate-600"
              >
                {t("paging.pageSize")}
              </Label>
              <Select
                id={pageSizeSelectId}
                value={pagination.size}
                onChange={(e) => pagination.onSizeChange?.(Number(e.target.value))}
                className="h-8 w-auto py-1 text-slate-700"
              >
                {pagination.allowedPageSizes.map((opt) => (
                  <option key={opt} value={opt}>
                    {opt}
                  </option>
                ))}
              </Select>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
