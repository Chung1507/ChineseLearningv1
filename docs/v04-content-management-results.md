# Quản trị nội dung v0.4 — T21–T25

## Luồng quản trị

1. Đăng nhập với role `ADMIN` đã được cấp trong cơ sở dữ liệu. Mở **Quản trị nội dung** và tải mẫu Excel. Có thể tạo bản nháp rỗng để nhập bằng tay.
2. Nhập workbook .xlsx. Lỗi được trả về cùng tên sheet, số dòng và cột. Tệp có lỗi bị từ chối toàn bộ. Bản nháp chỉnh bằng tay có thể lưu giữa chừng và dùng **Kiểm tra workbook** trước khi duyệt.
3. Mở chi tiết câu để kiểm tra nội dung, lựa chọn, đáp án và đoạn liên quan. Chọn một hoặc nhiều câu để duyệt hoặc từ chối. Sửa dữ liệu bản nháp xóa các quyết định duyệt cũ để kiểm tra lại nội dung đã thay đổi.
4. Xác nhận quyền nội dung trong METADATA. Lần xuất bản đầu thay ngân hàng câu hỏi đang hoạt động ở mọi phạm vi khai báo. Phạm vi chưa có câu đã duyệt trở thành ngân hàng trống. Lần bổ sung giữ các câu đã xuất bản và chỉ thêm câu đã duyệt của cùng lô.
5. Hoàn tác lô đang hoạt động để đưa từng phạm vi về bản ngay trước lần thay đầu tiên. Nếu lô mới hơn đã thay một phạm vi, API trả 409 kèm những phạm vi xung đột và toàn bộ giao dịch hoàn tác bị từ chối.
6. Muốn sửa nội dung đã xuất bản, sao chép lô thành bản nháp, sửa, duyệt và xuất bản lại. Bài làm cũ giữ phiên bản câu hỏi, cấu hình và dữ liệu đã lưu.

## Schema Excel

Mẫu do trang quản trị phát hành có đủ 10 sheet theo đúng tên và thứ tự cột bên dưới. Dòng đầu là tiêu đề. Sheet không dùng vẫn giữ dòng tiêu đề. Mã ngoài nên đặt dạng văn bản, dài tối đa 80 ký tự và gồm chữ ASCII, số, chấm, gạch nối hoặc gạch dưới. Tham chiếu trỏ tới dữ liệu trong cùng workbook.

| Sheet | Các cột theo thứ tự |
|---|---|
| METADATA | `key`, `value` |
| LESSONS | `external_id`, `lesson_no`, `title` |
| VOCABULARY | `external_id`, `lesson_id`, `hanzi`, `pinyin`, `meaning_vi` |
| GRAMMAR | `external_id`, `lesson_id`, `pattern`, `meaning_vi` |
| PASSAGES | `external_id`, `text` |
| LISTENING_SCRIPTS | `external_id`, `text` |
| QUESTIONS | `external_id`, `lesson_id`, `skill`, `type`, `prompt`, `explanation`, `stimulus_id`, `target` |
| QUESTION_OPTIONS | `question_id`, `role`, `id`, `text` |
| QUESTION_ANSWERS | `question_id`, `answer` |
| QUESTION_KNOWLEDGE | `question_id`, `knowledge_id` |

- METADATA có đúng 5 khóa. `hsk` nhận 1–3. `skills` là danh sách phân cách bằng dấu phẩy lấy từ `VOCABULARY`, `GRAMMAR`, `LISTENING`, `WRITING`, `READING`. `source` và `license` ghi nguồn và căn cứ quyền sử dụng. `rights_confirmed` nhận `true` hoặc `false`, phải là `true` trước khi xuất bản.
- Mỗi câu thuộc một bài học. Các mục kiến thức liên kết phải thuộc bài đó. Câu Nghe dùng mã ở LISTENING_SCRIPTS và câu Đọc dùng mã ở PASSAGES. Các nhóm khác để trống `stimulus_id`. Chỉ HANDWRITING dùng `target` và giá trị là một chữ Hán.
- Vai trò lựa chọn dùng chữ thường. SINGLE_CHOICE và MULTIPLE_CHOICE dùng `options`, FILL_IN_BLANK dùng `blanks`, MATCHING dùng `left` và `right`, WORD_ORDER dùng `tokens`.
- Cột `answer` chứa một đối tượng JSON theo đúng trường của loại câu. Ví dụ `{"optionId":"a"}`, `{"optionIds":["a","c"]}`, `{"boolean":true}`, `{"map":{"gap1":"是"}}`, `{"tokenIds":["i","am"]}`, `{"text":"Tôi là học sinh"}` hoặc `{"strokes":[[[0.2,0.5],[0.8,0.5]]]}`. Ba loại nhập chữ Hán, Pinyin và dịch dùng trường `text`.
- Giới hạn 2 MiB và 4.000 dòng dữ liệu mỗi workbook. Ô công thức, ô lỗi, macro, đối tượng nhúng và workbook liên kết ngoài bị từ chối. Parser dùng Apache POI và giới hạn dữ liệu giải nén. [Apache POI](https://poi.apache.org/download.cgi).

## Quyết định nghiệp vụ

- Phạm vi xuất bản là cấp HSK × nhóm kiến thức. Mã câu giữ nguyên trong cùng phạm vi để tăng số phiên bản. Chuyển sang phạm vi khác tạo định danh câu riêng.
- Bài học và mục kiến thức CMS được vật chất hóa theo lô. Bài học xuất hiện công khai khi có câu thuộc bản phát hành đang hoạt động. Dữ liệu kiến thức cũ ngoài CMS được giữ để tiếp tục duyệt. Bank sinh đề dùng membership của bản phát hành đang hoạt động.
- Admin chịu trách nhiệm xác nhận quyền sử dụng. Hệ thống lưu nguồn, giấy phép, lô và mã băm của tệp nhập gốc nếu có. Một workbook dùng chung nguồn và giấy phép. Bản sao từ lô cũ yêu cầu xác nhận lại quyền.
- Cập nhật lô dùng revision. Giao dịch xuất bản, bổ sung và hoàn tác dùng khóa ghi trong PostgreSQL. Xóa chỉ áp dụng cho bản nháp. Bản phát hành hoặc phiên bản câu từng xuất bản được giữ lại để bảo toàn bài làm và mốc hoàn tác.

## Nghiệm thu

| Task | Tiêu chí đã kiểm tra và đạt |
|---|---|
| T21 | Đọc role từ DB, chặn guest/User, kiểm tra CSRF. Tạo, sửa, xóa bản nháp và giữ nguồn/giấy phép trên phiên bản đã xuất bản. |
| T22 | Tải mẫu đủ 10 sheet. Nhập tệp .xlsx với mã ngoài và từ chối tệp sai đuôi hoặc chứa công thức. |
| T23 | Lỗi công thức và đáp án được định vị theo sheet/dòng/cột. Tệp lỗi không tạo lô và không đổi bản phát hành đang hoạt động. |
| T24 | Duyệt một câu hoặc nhiều câu, bắt buộc xác nhận quyền nội dung, thay phạm vi bằng phần đã duyệt và bổ sung mà không mất membership trước. |
| T25 | Hoàn tác khôi phục đúng release trước. Phát hiện lô chồng lấn và giữ mọi phạm vi nguyên trạng khi từ chối. Bài làm cũ tiếp tục dùng và chấm theo phiên bản đã ghim. |

### Kiểm tra đã chạy

- Backend `mvnw.cmd -q verify` đạt 77 kiểm thử trên PostgreSQL 18.1 sạch, gồm kiểm thử hồi quy v0.2–v0.3, áp dụng migration và các ca tích hợp CMS.
- Chromium desktop với ứng dụng thật và phiên Admin kiểm thử. Guest bị chặn. Tải mẫu, từ chối tệp có công thức, nhập tệp hợp lệ, duyệt từng câu và hàng loạt, xuất bản thay phạm vi, bổ sung, hoàn tác, sao chép, sửa và xóa bản nháp đều đạt.
- Flyway V3 áp dụng thành công trên bản sao PostgreSQL 18.1 đã chạy v0.3.
- Frontend build và lint đạt. Màn hình CMS tải theo route. Vite vẫn báo bundle chính vượt ngưỡng cảnh báo 500 kB.

## Bổ sung bộ lọc duyệt câu hỏi

- Có thể kết hợp bài học, nhóm kiến thức và trạng thái. Ô tìm kiếm khớp mã câu hoặc nội dung và hỗ trợ gõ tiếng Việt không dấu. Đổi bộ lọc xóa các ô chọn cũ và đưa bảng về trang đầu.
- **Duyệt theo bộ lọc** hiện số câu sẽ duyệt trên mọi trang của kết quả, gồm câu chờ duyệt và câu từng bị từ chối. Hộp xác nhận báo số câu sẽ được duyệt lại. Câu đã duyệt và câu đã xuất bản giữ nguyên trạng thái.
- Chromium với API mô phỏng đã kiểm tra tìm kiếm, kết hợp bộ lọc, hủy xác nhận, gửi đúng 11 mã câu trên hai trang, giữ nguyên các câu ngoài phạm vi và xóa bộ lọc. Build và lint đạt.
