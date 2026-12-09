"use client";

import { useEffect, useRef } from "react";

interface ModalProps {
  open: boolean;
  onClose: () => void;
  title: string;
  children: React.ReactNode;
}

/**
 * Dialog native: Escape menutup, fokus terkunci di dalam dialog, dan tombol
 * "Tutup" selalu ada. Di HP tampil sebagai lembar dari bawah (lihat dialog.sheet).
 */
export function Modal({ open, onClose, title, children }: ModalProps) {
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dlg = ref.current;
    if (!dlg) return;
    if (open && !dlg.open) dlg.showModal();
    if (!open && dlg.open) dlg.close();
  }, [open]);

  return (
    <dialog
      ref={ref}
      className="sheet"
      aria-labelledby="modal-title"
      onClose={onClose}
      onClick={(e) => {
        if (e.target === ref.current) onClose();
      }}
    >
      {open && (
        <div className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <h2 id="modal-title" className="h-sec">
              {title}
            </h2>
            <button type="button" className="btn btn-secondary shrink-0" onClick={onClose}>
              Tutup
            </button>
          </div>
          <div className="mt-3">{children}</div>
        </div>
      )}
    </dialog>
  );
}
