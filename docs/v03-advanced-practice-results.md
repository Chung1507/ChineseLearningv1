# Nghiệm thu v0.3 — Advanced Practice

## T16 — Quyết định TTS và viết tay

- Chọn eSpeak NG CLI với giọng Mandarin `cmn`, chạy offline theo cấu hình của backend. Công cụ có giấy phép GPL-3.0-or-later. Dự án gọi executable được cấu hình và không đóng gói công cụ. Không có quota của nhà cung cấp. Ứng dụng giới hạn tối đa 2 tiến trình tổng hợp đồng thời, 5 giây mỗi lượt, 400 ký tự đầu vào và WAV tối đa 2 MiB. Cache tách theo nội dung, giọng, ngôn ngữ và phiên bản engine. Chỉ dùng nội dung được phép tổng hợp và lưu trữ. [eSpeak NG](https://github.com/espeak-ng/espeak-ng), [giọng Mandarin trong bản phát hành](https://github.com/espeak-ng/espeak-ng/releases).
- Web Speech API lấy danh sách giọng theo thiết bị. Practice chỉ fallback với giọng Mandarin có `localService`. Test dùng backend. [MDN getVoices](https://developer.mozilla.org/en-US/docs/Web/API/SpeechSynthesis/getVoices), [MDN localService](https://developer.mozilla.org/en-US/docs/Web/API/SpeechSynthesisVoice/localService).
- Canvas dùng Pointer Events cho chuột, bút và cảm ứng. Lưu tọa độ chuẩn hóa 0–1, tối đa 32 nét và 256 điểm mỗi nét. Server lấy 16 mẫu cách đều theo quãng đường từng nét rồi đối chiếu thứ tự, hướng, sai số trung bình và hai đầu nét với mẫu gắn với chữ mục tiêu. Ngưỡng là 0,12 sai số trung bình và 0,19 sai số ở đầu hoặc cuối nét. Cách chấm yêu cầu căn theo ô viết và chỉ áp dụng cho chữ có mẫu đã biên soạn. [MDN Pointer Events](https://developer.mozilla.org/en-US/docs/Web/API/Pointer_events).

## Hợp đồng câu hỏi v1 mở rộng

| Loại | Trường công khai trong prompt | Trường trả lời và khóa chấm |
|---|---|---|
| MULTIPLE_CHOICE | `options`, mỗi mục có `id` và `text` | `optionIds` |
| TRUE_FALSE | `text` | `boolean` |
| FILL_IN_BLANK | `blanks`, mỗi mục có `id` và `text` | `map` từ mã ô sang văn bản |
| MATCHING | `left` và `right`, gồm `id` và `text` | `map` từ mã trái sang mã phải |
| WORD_ORDER | `tokens`, mỗi mục có `id` và `text` | `tokenIds` theo thứ tự |
| HANDWRITING | `target`, chữ mẫu đã xác định | `strokes`, mảng các nét chứa điểm `[x,y]` |
| TRANSLATION | `text` | `text` |

Các loại đều có `prompt.text`. Dịch và điền chỗ trống dùng NFC, bỏ khoảng trắng thừa và dấu kết câu, so sánh không phân biệt hoa thường và giữ dấu tiếng Việt. Nhiều lựa chọn trừ số lựa chọn sai và chặn tại 0. Điền chỗ trống và ghép cặp chia điểm theo phần đúng. Thứ tự từ và viết tay chấm toàn phần theo đáp án mẫu.

## Kết quả theo task

| Task | Kết quả |
|---|---|
| T16 | Có quyết định TTS, cơ chế kiểm tra giọng Mandarin và đặc tả nét. Việc giải nén eSpeak NG MSI bị công cụ thực thi chặn nên chưa xác minh tổng hợp thực bằng CLI trên máy này. |
| T17 | Sáu renderer và bộ chấm được nối với autosave, chấm Practice và chấm Test. Kiểm thử điểm thành phần, đáp án trống, thứ tự và chuẩn hóa văn bản. |
| T18 | Nghe dùng stimulus đã ghim theo phiên bản. Test dùng quota hai lượt trên mỗi stimulus, dùng chung giữa các câu và khóa lượt ở PostgreSQL. Lỗi tổng hợp hoặc tải phía server không trừ lượt và điểm tối đa của bài được giữ nguyên. Test chỉ nhận WAV hoặc lỗi, dữ liệu fallback chỉ có trong Practice. |
| T19 | Vẽ bằng chuột và cảm ứng, hoàn tác/xóa nét, lưu và khôi phục qua revision. Chấm theo nét mẫu và hướng, hiển thị lại nét trong phản hồi và báo cáo. |
| T20 | Đề hỗ trợ 5 nhóm và 10 loại câu. Đoạn đọc dùng chung stimulus và hiện xuyên suốt các câu liên quan. Báo cáo hiển thị điểm, điểm tối đa và tỷ lệ theo nhóm. |

## Kiểm tra đã chạy

- Backend `mvnw.cmd -q verify` trên PostgreSQL 18.1 riêng với profile `local`. 74 kiểm thử đạt, gồm hồi quy v0.2, Flyway V2, chấm điểm thành phần, kiểm tra chủ bài, giữ điểm tối đa khi thiếu audio và ba yêu cầu phát đồng thời chỉ có hai lần thành công.
- Frontend `npm.cmd run build` và `npm.cmd run lint` đạt. Vite vẫn cảnh báo chunk JS chính vượt 500 kB.
- Chromium desktop hoàn tất Test 9/9 điểm qua 5 nhóm, dùng đủ sáu renderer T17 và viết tay bằng chuột. Xác nhận hai câu dùng chung đoạn đọc và Test giới hạn hai lượt phát WAV mẫu cache. Transcript không xuất hiện trong dữ liệu Test.
- Chromium mobile mô phỏng vẽ nét bằng cảm ứng, lưu tự động, tải lại và chấm được 1/1 điểm theo mẫu. Chromium headless không phát hiện giọng Mandarin cục bộ. Đã xác minh điều kiện chọn câu và API trả văn bản cho fallback Practice, chưa phát giọng Mandarin thật qua trình duyệt.

Dữ liệu local thêm một bài minh họa. Nội dung bên ngoài và việc phát hành ngân hàng câu chính thức chưa thuộc nghiệm thu này.
