import { useMemo, useState, type SyntheticEvent } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  flexRender,
  getCoreRowModel,
  useReactTable,
  type ColumnDef,
  type RowSelectionState,
} from "@tanstack/react-table";
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  Download,
  Pencil,
  Plus,
  Search,
  Trash2,
  Upload,
} from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, useNavigate, useSearchParams } from "react-router";
import { apiClient } from "../../api/client";
import { extractApiError, type PagedUserSummary, type UserSummary } from "../../api/types";
import { ConfirmDialog } from "../../components/common/ConfirmDialog";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { Pagination } from "../../components/common/Pagination";
import { AppLayout } from "../../components/layout/AppLayout";
import { Badge } from "../../components/ui/Badge";
import { Button } from "../../components/ui/Button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "../../components/ui/Card";
import { Input } from "../../components/ui/Input";
import { Label } from "../../components/ui/Label";
import { useAuth } from "../auth/AuthProvider";
import { ExportModal } from "./ExportModal";

const ALLOWED_PAGE_SIZES = [5, 10, 20, 50] as const;
const DEFAULT_PAGE_SIZE = 10;
const DEFAULT_SORT = "username,asc";
const SORTABLE_FIELDS = new Set(["username", "email", "enabled"]);

interface DeleteTarget {
  ids: number[];
  username?: string;
}

function parseSortParam(raw: string | null): { field: string; direction: "asc" | "desc" } {
  if (!raw) {
    return { field: "username", direction: "asc" };
  }
  const [rawField, rawDir] = raw.split(",");
  const field = SORTABLE_FIELDS.has(rawField) ? rawField : "username";
  const direction = rawDir === "desc" ? "desc" : "asc";
  return { field, direction };
}

export function UsersListPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { setUser } = useAuth();
  const { pushMessage } = useFlashMessages();
  const [searchParams, setSearchParams] = useSearchParams();

  const usernameQuery = searchParams.get("username") ?? "";
  const emailQuery = searchParams.get("email") ?? "";
  const rawPage = Number(searchParams.get("page") ?? "1");
  const page = Number.isFinite(rawPage) && rawPage >= 1 ? Math.floor(rawPage) : 1;
  const rawSize = Number(searchParams.get("size") ?? String(DEFAULT_PAGE_SIZE));
  const size = ALLOWED_PAGE_SIZES.includes(rawSize as (typeof ALLOWED_PAGE_SIZES)[number])
    ? rawSize
    : DEFAULT_PAGE_SIZE;
  const { field: sortField, direction: sortDirection } = parseSortParam(searchParams.get("sort"));
  const sort = `${sortField},${sortDirection}`;

  const [usernameInput, setUsernameInput] = useState(usernameQuery);
  const [emailInput, setEmailInput] = useState(emailQuery);
  const [rowSelection, setRowSelection] = useState<RowSelectionState>({});
  const [exportOpen, setExportOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<DeleteTarget | null>(null);
  const [deleting, setDeleting] = useState(false);

  const { data, isLoading } = useQuery<PagedUserSummary>({
    queryKey: ["admin", "users", { usernameQuery, emailQuery, page, size, sort }],
    queryFn: async () => {
      const { data: result, error } = await apiClient.GET("/api/admin/users", {
        params: {
          query: {
            username: usernameQuery || undefined,
            email: emailQuery || undefined,
            page,
            size,
            sort,
            mode: "db",
          },
        },
      });
      if (error || !result) {
        throw new Error(t("messages.unexpectedError"));
      }
      return result;
    },
  });

  const items = useMemo(() => data?.items ?? [], [data?.items]);
  const totalElements = data?.totalElements ?? 0;
  const totalPages = data?.totalPages ?? 0;

  const updateParams = (next: {
    username: string;
    email: string;
    page: number;
    size: number;
    sort: string;
  }) => {
    const params = new URLSearchParams();
    if (next.username.trim()) {
      params.set("username", next.username.trim());
    }
    if (next.email.trim()) {
      params.set("email", next.email.trim());
    }
    if (next.page > 1) {
      params.set("page", String(next.page));
    }
    if (next.size !== DEFAULT_PAGE_SIZE) {
      params.set("size", String(next.size));
    }
    if (next.sort !== DEFAULT_SORT) {
      params.set("sort", next.sort);
    }
    setRowSelection({});
    setSearchParams(params);
  };

  const toggleSort = (field: string) => {
    const nextDirection =
      sortField === field && sortDirection === "asc" ? "desc" : "asc";
    updateParams({
      username: usernameQuery,
      email: emailQuery,
      page: 1,
      size,
      sort: `${field},${nextDirection}`,
    });
  };

  const renderSortHeader = (field: string, label: string) => {
    const active = sortField === field;
    return (
      <button
        type="button"
        onClick={() => toggleSort(field)}
        aria-label={t("screens.adminUsers.sortBy", { column: label })}
        className="inline-flex items-center gap-1 font-semibold text-slate-700 hover:text-sky-700"
      >
        <span>{label}</span>
        {active ? (
          sortDirection === "asc" ? (
            <ArrowUp className="h-3.5 w-3.5 text-sky-700" aria-hidden="true" />
          ) : (
            <ArrowDown className="h-3.5 w-3.5 text-sky-700" aria-hidden="true" />
          )
        ) : (
          <ArrowUpDown className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
        )}
      </button>
    );
  };

  const columns = useMemo<ColumnDef<UserSummary>[]>(
    () => [
      {
        id: "select",
        header: ({ table }) => (
          <input
            type="checkbox"
            aria-label={t("screens.adminUsers.selectAll")}
            checked={table.getIsAllRowsSelected()}
            onChange={table.getToggleAllRowsSelectedHandler()}
            className="h-4 w-4 rounded border-slate-300 text-sky-700 focus:ring-sky-600"
          />
        ),
        cell: ({ row }) => (
          <input
            type="checkbox"
            aria-label={t("screens.adminUsers.selectRow", { username: row.original.username })}
            checked={row.getIsSelected()}
            onChange={row.getToggleSelectedHandler()}
            className="h-4 w-4 rounded border-slate-300 text-sky-700 focus:ring-sky-600"
          />
        ),
      },
      {
        accessorKey: "username",
        header: () => renderSortHeader("username", t("user.username")),
        cell: ({ row }) => (
          <Link
            to={`/admin/master/users/${row.original.id}`}
            className="font-medium text-sky-700 hover:underline"
          >
            {row.original.username}
          </Link>
        ),
      },
      {
        accessorKey: "email",
        header: () => renderSortHeader("email", t("user.email")),
        cell: ({ getValue }) => getValue<string>(),
      },
      {
        id: "enabled",
        header: () => renderSortHeader("enabled", t("user.status")),
        cell: ({ row }) => (
          <div className="flex flex-wrap gap-1">
            <Badge variant={row.original.enabled ? "success" : "warning"}>
              {row.original.enabled ? t("user.active") : t("user.disabled")}
            </Badge>
            {row.original.accountLocked && (
              <Badge variant="danger">{t("user.locked")}</Badge>
            )}
          </div>
        ),
      },
      {
        accessorKey: "roles",
        header: () => t("user.roles"),
        cell: ({ getValue }) => (
          <div className="flex flex-wrap gap-1">
            {getValue<string[]>().map((role) => (
              <Badge key={role} variant="default">
                {role}
              </Badge>
            ))}
          </div>
        ),
      },
      {
        id: "actions",
        header: () => t("screens.adminUsers.actions"),
        cell: ({ row }) => (
          <div className="flex items-center gap-1">
            <Link
              to={`/admin/master/users/${row.original.id}`}
              aria-label={t("screens.adminUsers.editRow", { username: row.original.username })}
              className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-slate-200 bg-white text-slate-700 hover:bg-slate-50 hover:text-sky-700"
            >
              <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
            </Link>
            <button
              type="button"
              aria-label={t("screens.adminUsers.deleteRow", { username: row.original.username })}
              disabled={deleting}
              onClick={() =>
                setDeleteTarget({ ids: [row.original.id], username: row.original.username })
              }
              className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-slate-200 bg-white text-red-600 hover:bg-red-50 disabled:opacity-50"
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
        ),
      },
    ],
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [deleting, sortDirection, sortField, t],
  );

  const table = useReactTable({
    data: items,
    columns,
    getRowId: (row) => String(row.id),
    state: { rowSelection },
    onRowSelectionChange: setRowSelection,
    getCoreRowModel: getCoreRowModel(),
    enableRowSelection: true,
  });

  const selectedIds = Object.keys(rowSelection)
    .filter((k) => rowSelection[k])
    .map((k) => Number(k));

  const handleSearch = (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    updateParams({ username: usernameInput, email: emailInput, page: 1, size, sort });
  };

  const handleClearSearch = () => {
    setUsernameInput("");
    setEmailInput("");
    updateParams({ username: "", email: "", page: 1, size, sort });
  };

  const executeDelete = async () => {
    if (!deleteTarget || deleteTarget.ids.length === 0) {
      return;
    }

    setDeleting(true);
    try {
      const { data: result, error } = await apiClient.POST("/api/admin/users/bulk-delete", {
        body: { userIds: deleteTarget.ids },
      });
      if (error || !result) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        pushMessage("error", apiError.message);
        return;
      }
      setDeleteTarget(null);
      setRowSelection({});
      if (result.selfDeleted) {
        queryClient.clear();
        setUser(null);
        pushMessage("info", t("screens.adminUsers.selfDeleted"));
        navigate("/login", { replace: true });
        return;
      }
      pushMessage("success", t("screens.adminUsers.deleted", { count: result.deletedCount }));
      await queryClient.invalidateQueries({ queryKey: ["admin", "users"] });
    } catch {
      pushMessage("error", t("messages.unexpectedError"));
    } finally {
      setDeleting(false);
    }
  };

  const noRows = items.length === 0;

  return (
    <AppLayout showAdminSidebar>
      <div className="space-y-4">
        <Card>
          <CardHeader>
            <CardTitle>{t("screens.adminUsers.title")}</CardTitle>
            <CardDescription>{t("screens.adminUsers.description")}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-5">
            <form
              onSubmit={handleSearch}
              className="flex flex-wrap items-end gap-3 rounded-md border border-slate-200 bg-slate-50 p-4"
            >
              <div className="w-full space-y-1 sm:w-48">
                <Label htmlFor="search-username">{t("user.username")}</Label>
                <Input
                  id="search-username"
                  value={usernameInput}
                  onChange={(e) => setUsernameInput(e.target.value)}
                />
              </div>
              <div className="w-full space-y-1 sm:w-60">
                <Label htmlFor="search-email">{t("user.email")}</Label>
                <Input
                  id="search-email"
                  value={emailInput}
                  onChange={(e) => setEmailInput(e.target.value)}
                />
              </div>
              <div className="flex items-center gap-2">
                <Button type="submit" size="sm">
                  <Search className="h-4 w-4" aria-hidden="true" />
                  <span>{t("button.search")}</span>
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={handleClearSearch}
                >
                  {t("button.clear")}
                </Button>
              </div>
            </form>

            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <div className="flex-1">
                <Pagination
                  page={page}
                  size={size}
                  totalElements={totalElements}
                  totalPages={totalPages}
                  onPageChange={(nextPage) =>
                    updateParams({
                      username: usernameQuery,
                      email: emailQuery,
                      page: nextPage,
                      size,
                      sort,
                    })
                  }
                />
              </div>
              <div className="flex items-center gap-2">
                <Label htmlFor="page-size-select" className="whitespace-nowrap text-xs text-slate-600">
                  {t("paging.pageSize")}
                </Label>
                <select
                  id="page-size-select"
                  value={size}
                  onChange={(e) =>
                    updateParams({
                      username: usernameQuery,
                      email: emailQuery,
                      page: 1,
                      size: Number(e.target.value),
                      sort,
                    })
                  }
                  className="h-8 rounded-md border border-slate-300 bg-white px-2 text-sm text-slate-700 focus:border-sky-600 focus:outline-none focus:ring-1 focus:ring-sky-600"
                >
                  {ALLOWED_PAGE_SIZES.map((opt) => (
                    <option key={opt} value={opt}>
                      {opt}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="overflow-x-auto rounded-md border border-slate-200">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50">
                  {table.getHeaderGroups().map((headerGroup) => (
                    <tr key={headerGroup.id}>
                      {headerGroup.headers.map((header) => {
                        const isSorted = header.column.id === sortField;
                        const ariaSort = SORTABLE_FIELDS.has(header.column.id)
                          ? isSorted
                            ? sortDirection === "asc"
                              ? "ascending"
                              : "descending"
                            : "none"
                          : undefined;
                        return (
                          <th
                            key={header.id}
                            aria-sort={ariaSort}
                            className="px-4 py-2.5 text-left font-semibold text-slate-700"
                          >
                            {header.isPlaceholder
                              ? null
                              : flexRender(header.column.columnDef.header, header.getContext())}
                          </th>
                        );
                      })}
                    </tr>
                  ))}
                </thead>
                <tbody className="divide-y divide-slate-100 bg-white">
                  {isLoading ? (
                    <tr>
                      <td
                        colSpan={columns.length}
                        className="px-4 py-6 text-center text-slate-500"
                      >
                        {t("app.loading")}
                      </td>
                    </tr>
                  ) : noRows ? (
                    <tr>
                      <td
                        colSpan={columns.length}
                        className="px-4 py-6 text-center text-slate-500"
                      >
                        {t("paging.noItemsFound")}
                      </td>
                    </tr>
                  ) : (
                    table.getRowModel().rows.map((row) => (
                      <tr key={row.id} className="hover:bg-slate-50">
                        {row.getVisibleCells().map((cell) => (
                          <td key={cell.id} className="px-4 py-2.5 text-slate-700">
                            {flexRender(cell.column.columnDef.cell, cell.getContext())}
                          </td>
                        ))}
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
              <div className="flex flex-wrap items-center gap-2">
                <Link to="/admin/master/users/new">
                  <Button type="button" size="sm">
                    <Plus className="h-4 w-4" aria-hidden="true" />
                    <span>{t("button.add")}</span>
                  </Button>
                </Link>
                <Button
                  type="button"
                  variant="danger"
                  size="sm"
                  disabled={selectedIds.length === 0 || deleting}
                  onClick={() => setDeleteTarget({ ids: selectedIds })}
                >
                  <Trash2 className="h-4 w-4" aria-hidden="true" />
                  <span>
                    {selectedIds.length > 0
                      ? t("screens.adminUsers.deleteSelected", { count: selectedIds.length })
                      : t("button.delete")}
                  </span>
                </Button>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <Link to="/admin/master/users/import">
                  <Button type="button" variant="outline" size="sm">
                    <Upload className="h-4 w-4" aria-hidden="true" />
                    <span>{t("button.upload")}</span>
                  </Button>
                </Link>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={noRows}
                  onClick={() => setExportOpen(true)}
                >
                  <Download className="h-4 w-4" aria-hidden="true" />
                  <span>{t("button.download")}</span>
                </Button>
                <Link to="/admin/master">
                  <Button type="button" variant="ghost" size="sm">
                    {t("button.back")}
                  </Button>
                </Link>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>

      <ExportModal
        open={exportOpen}
        onClose={() => setExportOpen(false)}
        username={usernameQuery}
        email={emailQuery}
      />

      <ConfirmDialog
        open={deleteTarget !== null}
        title={t("screens.adminUsers.confirmDeleteTitle")}
        message={
          deleteTarget?.username
            ? t("screens.adminUsers.confirmDeleteSingle", { username: deleteTarget.username })
            : t("screens.adminUsers.confirmDelete", { count: deleteTarget?.ids.length ?? 0 })
        }
        confirmLabel={t("button.delete")}
        cancelLabel={t("button.cancel")}
        closeLabel={t("button.close")}
        confirmVariant="danger"
        busy={deleting}
        onConfirm={() => void executeDelete()}
        onCancel={() => setDeleteTarget(null)}
      />
    </AppLayout>
  );
}
