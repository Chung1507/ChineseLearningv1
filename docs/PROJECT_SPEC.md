# ChineseLearning — Lean Project Specification v1.0

Trạng thái: bản thiết kế triển khai đề xuất; 59 yêu cầu khảo sát là cơ sở, không mặc định phê duyệt mọi chi tiết kỹ thuật. Mục tiêu: website miễn phí cho người học tiếng Trung, luyện và đánh giá kiến thức đã học ở nơi khác, không dạy học hoặc mô phỏng bắt buộc kỳ thi chính thức.

## Phạm vi và yêu cầu gốc
| ID | Nội dung đã xác nhận |
|---|---|
| REQ-001 | Phục vụ cộng đồng người học tiếng Trung |
| REQ-002 | Miễn phí |
| REQ-003 | Mọi người học, không giới hạn mục đích |
| REQ-004 | Luyện tập, kiểm tra, đánh giá; không giảng dạy |
| REQ-005 | HSK là phân loại kiến thức, không bắt buộc đề thi chính thức |
| REQ-006 | Spring Boot và React |
| REQ-007 | Chỉ HSK 3.0 |
| REQ-008 | MVP HSK 1–3 |
| REQ-009 | Phân nhóm theo bài giáo trình |
| REQ-010 | Giáo trình HSK mới |
| REQ-011 | Từ vựng, nghe, viết, ngữ pháp, đọc |
| REQ-012 | Không luyện nói/phát âm trong MVP |
| REQ-013 | Một/nhiều bài, một/nhiều cấp HSK |
| REQ-014 | Một/nhiều/tất cả nhóm kiến thức |
| REQ-015 | Practice và Test |
| REQ-016 | Sinh đề động từ ngân hàng |
| REQ-017 | Số câu preset và tùy chỉnh |
| REQ-018 | Phân bổ tự động hoặc thủ công |
| REQ-019 | Practice không giới hạn; Test tùy chọn thời gian |
| REQ-020 | Practice chấm từng câu, không sửa sau chấm; Test điều hướng tự do, đánh dấu, sửa trước nộp |
| REQ-021 | Autosave, lưu thoát, tiếp tục |
| REQ-022 | Guest làm bài và xem kết quả không cần đăng nhập |
| REQ-023 | Google login duy nhất |
| REQ-024 | Chấm theo loại, điểm thành phần, tổng và theo nhóm |
| REQ-025 | Nhập chữ Hán và kiểm tra nét theo chữ mục tiêu; không nhận diện tự do |
| REQ-026 | Practice nghe không giới hạn; Test giới hạn hệ thống |
| REQ-027 | TTS thời gian thực |
| REQ-028 | AI hỗ trợ tạo ngân hàng câu hỏi |
| REQ-029 | Import theo HSK, kiểm tra, sửa, xuất bản thủ công; AI bên ngoài, không API AI runtime |
| REQ-030 | Báo cáo từng câu, đáp án, giải thích, nhóm, bài, mục kiến thức, đề xuất và luyện lại câu sai |
| REQ-031 | Không báo lỗi câu hỏi từ người dùng |
| REQ-032 | Không phân loại độ khó |
| REQ-033 | UI tiếng Việt, có khả năng mở rộng đa ngôn ngữ |
| REQ-034 | Responsive desktop/tablet/mobile, không PWA/native |
| REQ-035 | Trang chủ vào theo HSK, nhóm hoặc mode; chung cấu hình |
| REQ-036 | Xem và chọn từng mục từ vựng/ngữ pháp |
| REQ-037 | 10 loại câu hỏi bên dưới |
| REQ-038 | Dịch: một đáp án cố định, đúng/sai sau chuẩn hóa |
| REQ-039 | Pinyin dấu hoặc số, đúng âm tiết và thanh |
| REQ-040 | Lịch sử hoàn thành chỉ User, đồng bộ thiết bị, luyện lại câu sai |
| REQ-041 | Guest login chỉ chuyển bài đang làm |
| REQ-042 | Guest tối đa 1 bài đang làm; User nhiều bài |
| REQ-043 | Một role Admin |
| REQ-044 | Import chỉ .xlsx |
| REQ-045 | Replace toàn bộ phạm vi khi publish |
| REQ-046 | Một lỗi từ chối toàn file, không thay đổi bank |
| REQ-047 | Rollback phiên bản ngay trước trong phạm vi |
| REQ-048 | Review từng câu/hàng loạt trước publish |
| REQ-049 | Publish phần đã duyệt thay toàn bộ bank cũ, bổ sung phần còn lại sau |
| REQ-050 | Admin tìm/xem thông tin cơ bản, khóa/mở User |
| REQ-051 | Admin cấu hình nghiệp vụ; developer cấu hình kỹ thuật/bí mật |
| REQ-052 | Start Small, Scale Later |
| REQ-053 | Ưu tiên 0 đồng/tháng, chấp nhận giới hạn free tier |
| REQ-054 | Cache hợp lệ → server TTS → browser TTS chỉ Practice; loại câu không có audio phù hợp khỏi đề mới |
| REQ-055 | Audio lỗi giữa bài: giữ câu và mẫu số, bỏ trống 0 |
| REQ-056 | Retention Guest, bài bỏ dở và lịch sử hoàn thành |
| REQ-057 | User tự xóa từng bài, toàn lịch sử, tài khoản |
| REQ-058 | Dùng trực tiếp giáo trình nếu có quyền sử dụng/phân phối |
| REQ-059 | Local + Production; Staging khi cần |

## Luồng chính
Trang chủ → chọn mode, HSK/bài/mục kiến thức, nhóm, số câu, phân bổ, thời gian → kiểm tra đủ câu → tạo Attempt cố định → trả lời/lưu → nộp → báo cáo → luyện lại câu sai (attempt mới). Guest dùng phiên ẩn danh; User xem lịch sử riêng. Practice có thể bỏ qua và quay lại; câu đã chấm chỉ đọc. Test không trả đáp án trước khi kết thúc. Đề có thời hạn không dừng khi thoát (đề xuất); server quyết định deadline, chấm các câu đã lưu trước hạn. Không thay câu khi bank thay đổi.

## Question contract và chấm điểm (đề xuất triển khai)
Mỗi câu tối đa 1 điểm, không điểm âm; tổng = tổng điểm đạt / tổng điểm tối đa × 100, không phải điểm HSK chính thức. Lưu điểm chính xác đến 4 chữ số thập phân, làm tròn hiển thị 2. Trạng thái CORRECT/PARTIALLY_CORRECT/INCORRECT/UNANSWERED. Một nhóm chính mỗi câu, có thể gắn nhiều mục kiến thức.
| Type | Answer payload | Quy tắc |
|---|---|---|
| SINGLE_CHOICE | optionId | khớp ID |
| MULTIPLE_CHOICE | optionIds[] | max(0, (số đúng chọn − số sai chọn)/số đáp án đúng) |
| TRUE_FALSE | boolean | khớp |
| HANZI_INPUT | text | so sánh chuỗi chuẩn hóa |
| PINYIN_INPUT | text | chuyển dấu/số về âm tiết + thanh; khớp toàn bộ |
| FILL_IN_BLANK | map blankId:text | tỷ lệ ô đúng |
| MATCHING | map leftId:rightId | tỷ lệ cặp đúng |
| WORD_ORDER | tokenIds[] | khớp thứ tự ID |
| HANDWRITING | strokes[][] | kiểm tra chữ mục tiêu; thuật toán/tolerance cần spike |
| TRANSLATION | text | một đáp án chuẩn, đúng/sai |

Chuẩn hóa đề xuất: NFC, trim; chữ Hán bỏ khoảng trắng và dấu câu cuối theo chính sách rõ ràng, không bỏ dấu tiếng Việt; Pinyin không phân biệt hoa thường, hỗ trợ ü/v/u:, thanh nhẹ 0/5, không tự bỏ thanh; cần test tách âm tiết mơ hồ. Không gửi answerKey/explanation trong Test. Handwriting cần kiểm tra server; nếu gửi chữ mẫu hoặc dữ liệu nét có thể tiết lộ đáp án, thiết kế prompt biết chữ mục tiêu hoặc giới hạn dạng bài tương ứng. Không tuyên bố Hanzi Writer tự giải quyết chấm server.

## Defaults đề xuất, chưa phê duyệt
Preset 10/20/30/50/100, mặc định 20, min 1 max 200 (min 1 để thử bank nhỏ); mỗi nhóm chọn ít nhất 1 câu; chia đều, phần dư theo thứ tự nhóm ổn định, thiếu câu thì báo và đề nghị sửa cấu hình, không tự giảm. User tối đa 10 bài đang làm; Test nghe 2 lượt/audio; thời gian 1–180 phút. Retention Guest 7 ngày không hoạt động, User bỏ dở 30 ngày, hoàn thành 365 ngày, hủy 7 ngày. Các tham số nghiệp vụ cấu hình được trong giới hạn an toàn. Snapshot quy tắc khi tạo attempt. Nếu login gặp giới hạn: giữ guest attempt và yêu cầu giải phóng chỗ trước khi chuyển (không tự hủy).

## CMS và dữ liệu
Import .xlsx → validate toàn bộ → draft → review → publish atomic. Lần publish đầu thay bank cũ trong scope, lần bổ sung chỉ thêm phần đã duyệt cùng dataset. Rollback về snapshot trước lần replace đầu (đề xuất). Không sửa phiên bản câu hỏi đã dùng. Không publish khi quyền nội dung chưa được xác minh. AI tạo dữ liệu ngoài ứng dụng, Admin kiểm tra chất lượng tiếng Trung. Không cần AI API.

## Ngoài MVP
Giảng dạy, nói/phát âm, nhận diện chữ viết tự do, HSK 4–9, AI runtime, độ khó, báo lỗi câu hỏi, đa ngôn ngữ UI, PWA/native, RBAC động, SRS/dashboard tiến độ dài hạn (tạm hoãn), xuất dữ liệu tự phục vụ. Nghĩa vụ pháp lý về dữ liệu vẫn cần đáp ứng.

## Điều kiện phát hành
v0.1 chạy local với dữ liệu tự biên soạn, không phụ thuộc bản quyền giáo trình. Trước khi mời bạn bè: HTTPS, kiểm tra quyền sở hữu attempt, giới hạn request, thông báo quyền riêng tư, xóa dữ liệu, backup/restore, nội dung hợp pháp. Hạ tầng/TTS 0 đồng chưa xác minh; không tự bật trả phí. Không cần chờ hoàn thành tài liệu khác mới code.
