import { useMemo, useState, type SyntheticEvent } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import type { RowSelectionState } from "@tanstack/react-table";
import { Download, Pencil, Plus, Search, Trash2, Upload } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, useNavigate } from "react-router";
import { apiClient } from "../../api/client";
import { queryKeys } from "../../api/queryKeys";
import { extractApiError, type PagedUserSummary, type UserSummary } from "../../api/types";
import { ConfirmDialog } from "../../components/common/ConfirmDialog";
import { ConflictAlert } from "../../components/common/ConflictAlert";
import { DataTable, type DataTableColumnDef } from "../../components/common/DataTable";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { AppLayout } from "../../components/layout/AppLayout";
import { Badge } from "../../components/ui/Badge";
import { Button, buttonVariants } from "../../components/ui/Button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "../../components/ui/Card";
import { Checkbox } from "../../components/ui/Checkbox";
import { Input } from "../../components/ui/Input";
import { Label } from "../../components/ui/Label";
import { useListQueryParams } from "../../hooks/useListQueryParams";
import { useAuth } from "../auth/AuthProvider";
import { ExportModal } from "./ExportModal";

const FILTER_KEYS = ["username", "email"] as const;
const SORTABLE_FIELDS = ["username", "email", "enabled"] as const;
const SORTABLE_FIELD_SET = new Set<string>(SORTABLE_FIELDS);

interface DeleteTarget {
  ids: number[];
  username?: string;
}

export function UsersListPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { setUser } = useAuth();
  const { pushMessage } = useFlashMessages();

  const {
    page,
    size,
    sortField,
    sortDirection,
    sort,
    filters,
    setPage,
    setSize,
    toggleSort,
    setFilters,
    resetFilters,
    allowedPageSizes,
  } = useListQueryParams({
    filterKeys: FILTER_KEYS,
    sortableFields: SORTABLE_FIELDS,
    defaultSortField: "username",
    defaultPageSize: 10,
  });

  const usernameQuery = filters.username;
  const emailQuery = filters.email;

  const [usernameInput, setUsernameInput] = useState(usernameQuery);
  const [emailInput, setEmailInput] = useState(emailQuery);
  const [prevQuery, setPrevQuery] = useState({ username: usernameQuery, email: emailQuery });
  if (prevQuery.username !== usernameQuery || prevQuery.email !== emailQuery) {
    setPrevQuery({ username: usernameQuery, email: emailQuery });
    setUsernameInput(usernameQuery);
    setEmailInput(emailQuery);
  }
  const [rowSelection, setRowSelection] = useState<RowSelectionState>({});
  const [exportOpen, setExportOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<DeleteTarget | null>(null);
  const [deleting, setDeleting] = useState(false);

  const { data, isLoading, isError } = useQuery<PagedUserSummary>({
    queryKey: queryKeys.admin.users.list({ usernameQuery, emailQuery, page, size, sort }),
    queryFn: async () => {
      const { data: result, error } = await apiClient.GET("/api/admin/users", {
        params: {
          query: {
            username: usernameQuery || undefined,
            email: emailQuery || undefined,
            page,
            size,
            sort,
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

  const columns = useMemo<DataTableColumnDef<UserSummary>[]>(
    () => [
      {
        id: "select",
        header: ({ table }) => (
          <Checkbox
            aria-label={t("screens.adminUsers.selectAll")}
            checked={table.getIsAllRowsSelected()}
            onChange={table.getToggleAllRowsSelectedHandler()}
          />
        ),
        cell: ({ row }) => (
          <Checkbox
            aria-label={t("screens.adminUsers.selectRow", { username: row.original.username })}
            checked={row.getIsSelected()}
            onChange={row.getToggleSelectedHandler()}
          />
        ),
      },
      {
        accessorKey: "username",
        header: t("user.username"),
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
        header: t("user.email"),
        cell: ({ getValue }) => getValue<string>(),
      },
      {
        id: "enabled",
        header: t("user.status"),
        cell: ({ row }) => (
          <div className="flex flex-wrap gap-1">
            <Badge variant={row.original.enabled ? "success" : "warning"}>
              {row.original.enabled ? t("user.active") : t("user.disabled")}
            </Badge>
            {row.original.accountLocked && <Badge variant="danger">{t("user.locked")}</Badge>}
          </div>
        ),
      },
      {
        accessorKey: "roles",
        header: t("user.roles"),
        cell: ({ getValue }) => (
          <div className="flex flex-wrap gap-1">
            {getValue<string[]>().map((role) => (
              <Badge key={role} variant={role === "ROLE_ADMIN" ? "info" : "default"}>
                {t(`roles.names.${role}`, { defaultValue: role })}
              </Badge>
            ))}
          </div>
        ),
      },
      {
        id: "actions",
        header: t("screens.adminUsers.actions"),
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
    [deleting, t],
  );

  const selectedIds = Object.keys(rowSelection)
    .filter((k) => rowSelection[k])
    .map((k) => Number(k));

  const handleSearch = (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    setRowSelection({});
    setFilters({ username: usernameInput, email: emailInput });
  };

  const handleClearSearch = () => {
    setUsernameInput("");
    setEmailInput("");
    setRowSelection({});
    resetFilters();
  };

  const executeDelete = async () => {
    if (!deleteTarget || deleteTarget.ids.length === 0) {
      return;
    }

    setDeleting(true);
    try {
      const {
        data: result,
        error,
        response,
      } = await apiClient.POST("/api/admin/users/bulk-delete", {
        body: { userIds: deleteTarget.ids },
      });
      const status = response.status;
      if (error || !result) {
        setDeleteTarget(null);
        if (status !== 401) {
          const apiError = extractApiError(error, t("messages.unexpectedError"));
          pushMessage("error", apiError.message);
        }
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
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: queryKeys.admin.users.all }),
        queryClient.invalidateQueries({ queryKey: queryKeys.admin.summary }),
      ]);
    } catch {
      setDeleteTarget(null);
      pushMessage("error", t("messages.unexpectedError"));
    } finally {
      setDeleting(false);
    }
  };

  const noRows = items.length === 0;

  return (
    <AppLayout showAdminSidebar title={t("screens.adminUsers.title")}>
      <div className="space-y-4">
        <Card>
          <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
            <div>
              <CardTitle>{t("screens.adminUsers.title")}</CardTitle>
              <CardDescription>{t("screens.adminUsers.description")}</CardDescription>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <Link to="/admin/master/users/new" className={buttonVariants({ size: "sm" })}>
                <Plus className="h-4 w-4" aria-hidden="true" />
                <span>{t("button.add")}</span>
              </Link>
              <Link
                to="/admin/master/users/import"
                className={buttonVariants({ variant: "outline", size: "sm" })}
              >
                <Upload className="h-4 w-4" aria-hidden="true" />
                <span>{t("button.upload")}</span>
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
              <Link to="/admin/master" className={buttonVariants({ variant: "ghost", size: "sm" })}>
                {t("button.back")}
              </Link>
            </div>
          </CardHeader>
          <CardContent className="space-y-4">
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
                <Button type="button" variant="outline" size="sm" onClick={handleClearSearch}>
                  {t("button.clear")}
                </Button>
              </div>
            </form>

            {selectedIds.length > 0 && (
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-sky-200 bg-sky-50 px-3 py-2 text-sm text-sky-900">
                <span className="font-medium">
                  {t("screens.adminUsers.selectedCount", { count: selectedIds.length })}
                </span>
                <div className="flex items-center gap-2">
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    onClick={() => setRowSelection({})}
                  >
                    {t("button.clear")}
                  </Button>
                  <Button
                    type="button"
                    variant="danger"
                    size="sm"
                    loading={deleting}
                    onClick={() => setDeleteTarget({ ids: selectedIds })}
                  >
                    <Trash2 className="h-4 w-4" aria-hidden="true" />
                    <span>
                      {t("screens.adminUsers.deleteSelected", { count: selectedIds.length })}
                    </span>
                  </Button>
                </div>
              </div>
            )}

            {isError && <ConflictAlert message={t("messages.unexpectedError")} />}

            <DataTable<UserSummary>
              data={items}
              columns={columns}
              getRowId={(row) => String(row.id)}
              isLoading={isLoading}
              sortField={sortField}
              sortDirection={sortDirection}
              sortableFields={SORTABLE_FIELD_SET}
              onSortChange={(field) => {
                setRowSelection({});
                toggleSort(field);
              }}
              rowSelection={rowSelection}
              onRowSelectionChange={setRowSelection}
              enableRowSelection
              pagination={{
                page,
                size,
                totalElements,
                totalPages,
                onPageChange: (nextPage) => {
                  setRowSelection({});
                  setPage(nextPage);
                },
                allowedPageSizes,
                onSizeChange: (nextSize) => {
                  setRowSelection({});
                  setSize(nextSize);
                },
              }}
            />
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
