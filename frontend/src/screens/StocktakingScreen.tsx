import React from 'react';
import { Plus } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { StocktakeStatus } from '../types/wms';

export function StocktakingScreen() {
  const { stocktakes, navigate, can } = useWms();

  const statusMeta: Record<StocktakeStatus, { label: string; cls: string }> = {
    DRAFT: { label: 'Bản nháp (DRAFT)', cls: 'bg-warning-container text-on-warning-container' },
    COMPLETED: { label: 'Hoàn tất (COMPLETED)', cls: 'bg-success-container text-on-success-container' },
    CANCELLED: { label: 'Đã hủy (CANCELLED)', cls: 'bg-danger-container text-on-danger-container' },
  };

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Kiểm kê kho
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Quản lý các đợt kiểm kê đối chiếu số lượng hệ thống và số lượng thực tế tại kho.
          </p>
        </div>
        {can('STOCKTAKE_WRITE') && (
          <button
            type="button"
            onClick={() => navigate('stocktake-form')}
            className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] shrink-0"
          >
            <Plus className="w-[18px] h-[18px]" />
            <span>Tạo phiếu kiểm kê</span>
          </button>
        )}
      </div>

      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Mã phiếu kiểm kê
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Ngày kiểm kê
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Người tạo
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Số SP kiểm kê
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Trạng thái
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Thao tác
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {stocktakes.map((st) => {
                const meta = statusMeta[st.status];
                const isCancelled = st.status === 'CANCELLED';
                return (
                  <tr key={st.id} className="hover:bg-surface">
                    <td className="px-4 py-3.5 font-mono text-[13px]">
                      <button
                        type="button"
                        onClick={() => navigate('stocktake-form', { stocktakeId: st.id })}
                        className={`hover:underline font-medium ${
                          isCancelled ? 'text-on-surface-muted' : 'text-primary'
                        }`}
                      >
                        {st.code}
                      </button>
                    </td>
                    <td
                      className={`px-4 py-3.5 text-[14px] tabular-nums ${
                        isCancelled ? 'text-on-surface-muted' : 'text-on-surface'
                      }`}
                    >
                      {st.date}
                    </td>
                    <td
                      className={`px-4 py-3.5 text-[14px] ${
                        isCancelled ? 'text-on-surface-muted' : 'text-on-surface'
                      }`}
                    >
                      {st.createdBy}
                    </td>
                    <td
                      className={`px-4 py-3.5 text-[14px] text-right tabular-nums ${
                        isCancelled ? 'text-on-surface-muted' : 'text-on-surface'
                      }`}
                    >
                      {st.items.length}
                    </td>
                    <td className="px-4 py-3.5">
                      <span
                        className={`px-2.5 py-1 whitespace-nowrap rounded font-medium text-[12px] ${meta.cls}`}
                      >
                        {meta.label}
                      </span>
                    </td>
                    <td className="px-4 py-3.5 text-right space-x-1.5 whitespace-nowrap">
                      {st.status === 'DRAFT' ? (
                        <>
                          {can('STOCKTAKE_WRITE') && (
                            <button
                              type="button"
                              onClick={() => navigate('stocktake-form', { stocktakeId: st.id })}
                              className="px-2.5 py-1.5 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                            >
                              Chỉnh sửa bản nháp
                            </button>
                          )}
                          {can('STOCKTAKE_APPROVE') && (
                            <button
                              type="button"
                              onClick={() => navigate('stocktake-form', { stocktakeId: st.id })}
                              className="px-2.5 py-1.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[12px]"
                            >
                              Xác nhận kiểm kê
                            </button>
                          )}
                        </>
                      ) : (
                        <button
                          type="button"
                          onClick={() => navigate('stocktake-form', { stocktakeId: st.id })}
                          className="px-2.5 py-1.5 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                        >
                          Xem chi tiết
                        </button>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
