# Prompt: T10 — Nghiệm thu Core Practice trên trình duyệt thật

## CONTEXT

- `docs/BACKLOG.md` ghi nhận API/DOM PASS, trình duyệt thật NOT RUN. Đối chiếu T07–T10 và Definition of Done v0.1.
- Môi trường local theo `README.md`. Dùng PostgreSQL, backend profile local, frontend Vite và dữ liệu seed.
- Tham chiếu `practiceLifecycleHonorsOwnershipAndLocksConfirmedAnswers` trong `backend/src/test/java/com/chineselearning/ChineseLearningApplicationTests.java` để xác định dữ liệu được phép trả về và cách tính điểm.
- UI trong `frontend/src/features/` gồm `knowledge/KnowledgePages.tsx`, `practice/PracticePages.tsx`, `practice/PracticePage.tsx`, `practice/useDraftAnswer.ts` và `result/ResultPage.tsx`.

## TASK

Nghiệm thu T10 bằng trình duyệt thật trên desktop và viewport mobile. Ghi lại kịch bản có thể chạy lại, kết quả và bằng chứng kiểm tra UI cùng phản hồi mạng.

1. Vào bằng Guest, chọn HSK và bài học, cấu hình ít nhất 3 câu, xem preview rồi bắt đầu Practice.
2. Lưu câu trả lời, chuyển câu, bỏ qua, quay lại và reload. Kiểm tra bản nháp được khôi phục trước khi confirm.
3. Confirm một câu, kiểm tra feedback và khóa chỉnh sửa. Kiểm tra câu khác chưa confirm vẫn được giữ kín. Để một câu có bản nháp chưa confirm và một câu trống rồi submit.
4. Đối chiếu report với các thao tác thực tế, gồm điểm tổng, điểm từng câu, số câu chưa trả lời, đáp án và giải thích.

## RULES

- Chạy xuyên suốt qua UI với API và DB local thật. Mock, DOM giả và test API riêng lẻ không đủ để kết luận PASS.
- Kiểm tra response preview, tạo đề, đọc attempt, lưu và tải lại cùng DOM và bộ nhớ trình duyệt. Trước submit, từng câu chưa confirm không được lộ đáp án chuẩn, dấu hiệu lựa chọn đúng, giải thích hay kết quả chấm, kể cả sau khi confirm câu khác. Phân biệt dữ liệu người học nhập với đáp án chuẩn.
- Giữ nguyên dữ liệu hiện có và thay đổi đang làm dở. Không ghi cookie, token hoặc thông tin kết nối vào bằng chứng.
- Chỉ đề xuất sửa lỗi trực tiếp cản trở T10. Nêu rõ nếu cần thêm dependency.

## DEFINITION OF DONE

- [ ] Cả hai kích thước màn hình hoàn tất luồng chọn bài → report. Ghi trình duyệt, viewport, bước tái hiện và kết quả từng lần chạy.
- [ ] Reload giữ câu đã lưu, câu đã chấm bị khóa, không lộ key trước confirm. Ghi rõ các response và trạng thái UI đã kiểm tra.
- [ ] Điểm khớp quy tắc backend. Câu trống và bản nháp chưa confirm đều 0 điểm.
- [ ] Nếu sửa code, chạy kiểm tra tương ứng theo README và chạy lại luồng bị ảnh hưởng.
- [ ] Cập nhật dòng T10 trong `docs/BACKLOG.md` theo bằng chứng. Chỉ đánh dấu hoàn thành khi đủ tiêu chí. Với FAIL hoặc NOT RUN, ghi bước lỗi, nguyên nhân đã biết và phần chưa kiểm chứng.

## PLAN — làm trước khi code

1. Liệt kê file cần tạo, đường dẫn đầy đủ và mục đích.
2. Liệt kê file cần sửa, vị trí và nội dung dự kiến, chưa viết code.
3. Nêu thứ tự thực hiện, phụ thuộc, cách chạy trình duyệt và thu bằng chứng.
4. Nêu rủi ro với dữ liệu local, phiên Guest và các module liên quan.

Chờ tôi xác nhận kế hoạch trước khi sửa file hoặc bắt đầu triển khai.
