# Báo cáo Project I — Website Cửa hàng Thẻ quà tặng và E-Voucher (LaTeX / Overleaf)

## Cách mở nhanh trên Overleaf (khuyên dùng)

1. Tải tệp `docs/GiftCardShop_Report_Overleaf.zip` (**không giải nén**).
2. Trên [Overleaf](https://www.overleaf.com/), chọn **New Project** -> **Upload Project** -> chọn tệp `.zip`.
3. Kiểm tra **Menu -> Compiler** là **`pdfLaTeX`** và **Main document** là **`main.tex`**.
4. Mở **`main.tex`** và điền thông tin cá nhân ở đầu tệp (dòng 15--17): `\malop`, `\gvhd`, `\chuongtrinh`.
5. Nhấn **Recompile** để xuất tệp PDF báo cáo.

## Cấu trúc thư mục (7 chương chuẩn HUST)

- `main.tex` — Tệp chính khai báo thông tin sinh viên và ghép toàn bộ 7 chương + phụ lục.
- `preamble.tex` — Cấu hình tiếng Việt (`T5`, `babel[vietnamese]`), phông `mathptmx` (Times), căn lề chuẩn HUST, bảng lưới đen trắng.
- `chapters/cover.tex`, `chapters/abbreviations.tex` — Trang bìa chuẩn Trường CNTT&TT, ĐHBK Hà Nội và Danh mục từ viết tắt.
- `chapters/chap1.tex` — Chương 1: Khảo sát bài toán (Mô tả, Khảo sát, So sánh hệ thống, IPO, BFD, Kế hoạch & Rủi ro).
- `chapters/chap2.tex` — Chương 2: Đặc tả yêu cầu (Tác nhân, 16 Use Case, Đặc tả chi tiết 8 nhóm UC, Phi chức năng).
- `chapters/chap3.tex` — Chương 3: Phân tích yêu cầu (BCE, Activity, Sequence, Lớp miền, ERD 16 bảng).
- `chapters/chap4.tex` — Chương 4: Thiết kế chương trình (Kiến trúc, Máy trạng thái, Design Trade-offs, Data Dictionary, Package, Class Diagram, Chi tiết lớp, Giao diện).
- `chapters/chap5.tex` — Chương 5: Xây dựng chương trình minh họa (Công cụ, Thống kê mã nguồn, Đoạn mã gốc, Ảnh giao diện thật).
- `chapters/chap6.tex` — Chương 6: Kiểm thử chương trình (18 ca hộp đen, 24 test JUnit, 42 request Postman/Newman, Phi chức năng).
- `chapters/chap7.tex` — Chương 7: Hướng dẫn cài đặt và sử dụng (MySQL cục bộ, Docker Compose MySQL, Render/Vercel, Luồng Khách hàng & Admin).
- `chapters/conclusion.tex`, `chapters/refs.tex`, `chapters/appendix.tex` — Kết luận, Tài liệu tham khảo và Phụ lục A (51 API) & B.
- `figures/` — 11 sơ đồ UML/Draw.io phong cách đơn sắc + 11 ảnh chụp giao diện thực tế + logo HUST.
