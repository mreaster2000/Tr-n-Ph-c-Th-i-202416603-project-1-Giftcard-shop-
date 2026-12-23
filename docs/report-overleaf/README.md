# Gift Card Shop V2 — Báo cáo LaTeX (Overleaf-Ready)

## Cách mở và chỉnh sửa nhanh trên Overleaf

1. Tải file đóng gói sẵn `docs/GiftCardShop_Report_Overleaf.zip` (hoặc nén toàn bộ thư mục `docs/report-overleaf/`).
2. Đăng nhập [Overleaf](https://www.overleaf.com/) → chọn **New Project** → **Upload Project** → chọn file `.zip`.
3. Kiểm tra **Menu → Compiler**: chọn **`pdfLaTeX`** (mặc định của Overleaf) và **Main document**: **`main.tex`**.
4. Mở **`main.tex`** và điền thông tin cá nhân ngay ở đầu file (dòng 6–18):
   - `\svhoten` (đã điền sẵn `TRẦN PHÚC THÁI`)
   - `\svmssv` (đã điền sẵn `202416603`)
   - `\svemail`, `\malop`, `\gvhd`, `\chuongtrinh`
5. Nhấn **Recompile** để xuất file PDF báo cáo hoàn chỉnh.

## Cấu trúc thư mục

- `main.tex` — File chính khai báo biến thông tin sinh viên và ghép các chương.
- `preamble.tex` — Cấu hình phông chữ tiếng Việt (`T5`, `babel[vietnamese]`), căn lề chuẩn HUST, `listings`, `booktabs`, `longtable`.
- `chapters/cover.tex` — Trang bìa chuẩn Đại học Bách khoa Hà Nội.
- `chapters/chap1.tex` .. `chapters/chap5.tex` — 5 chương nội dung báo cáo đầy đủ.
- `chapters/refs.tex` — Tài liệu tham khảo.
- `figures/` — 18 hình ảnh chất lượng cao gồm 11 ảnh chụp màn hình thực tế từ hệ thống V2, 6 sơ đồ kiến trúc/UML/ERD tiếng Việt và logo HUST.
