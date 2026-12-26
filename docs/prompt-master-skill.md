# SKILL: prompt-master

---
name: prompt-master
description: Tạo prompt Markdown cho một task lập trình, yêu cầu lên kế hoạch trước khi sửa code.
disable-model-invocation: true
---
## Mục đích
Tạo prompt chuẩn gửi cho Codex với bất kỳ task nào.
Output là file `.md` gọn, đủ context, đúng flow: **Plan trước → Code sau**.

---

## Khi nào dùng skill này
- Chuẩn bị giao task cho Codex
- Task có nhiều file liên quan hoặc có risk break code cũ
- Muốn AI lên plan để duyệt trước khi code

---

## Cách gọi

```
/prompt-master [mô tả ngắn task cần làm]
```

Ví dụ:
```
/prompt-master thêm lệnh upload_event vào protocol C# DotNetty
/prompt-master tạo inventory.service.ts với addStock, deductStock
/prompt-master fix bug getStockLevel trả null thay vì 0
```

---

## Quy trình Claude thực hiện

### Bước 1 — Hỏi để lấy đủ context

Hỏi lần lượt, **không hỏi tất cả cùng lúc**:

```
① Reference code có sẵn không?
   (lệnh tương tự, file tương tự, pattern cần follow)
   → Quan trọng nhất, hỏi trước tiên

② Input / Output của task là gì?
   (format message, function signature, schema...)

③ Business rules đặc thù?
   (validation, exception, rule nghiệp vụ)

④ File / Module nào liên quan?
   (để biết scope và risk)
```

Nếu người dùng đã cung cấp đủ → bỏ qua câu hỏi tương ứng, không hỏi lại.

### Bước 2 — Đánh giá context theo độ quan trọng

Trước khi viết prompt, phân loại thông tin nhận được:

```
🔴 Bắt buộc — thiếu là AI làm sai:
   - Reference code / pattern cần follow
   - Input format chính xác
   - Business rules cốt lõi
   - Definition of Done

🟡 Nên có — thiếu hay sai 1 chỗ:
   - Bảng field / type
   - Điểm khác biệt so với reference
   - File path convention
   - Risk / side effect

🟢 Không cần — AI tự suy luận từ reference:
   - Mô tả chi tiết từng bước
   - Log format, timeout, dispose
   - Async/await pattern
   - Thứ tự xử lý nếu rõ từ reference
```

Chỉ đưa 🔴 và 🟡 vào prompt. Bỏ 🟢.

### Bước 3 — Viết prompt theo cấu trúc chuẩn

```markdown
# Prompt: [Tên task]

---

## CONTEXT

### [Reference code — nếu có]
// [PASTE: ...] hoặc paste thẳng nếu đã có

### [Input format — nếu có]
[format string, schema, interface...]

### [Bảng field — nếu có nhiều field]
| # | Field | Type | Ghi chú |

### [Điểm khác biệt so với reference — nếu có]
> Khác ở: [liệt kê ngắn]

---

## TASK

[Mô tả task 1–3 dòng, rõ scope]
[Các bước xử lý nếu task có sequence]

---

## RULES

✦ [Rule 1 — ngắn, rõ]
✦ [Rule 2]
✦ [Thêm nếu có]

---

## DEFINITION OF DONE

□ [Điều kiện 1]
□ [Điều kiện 2]
□ [Build / test pass]
□ [Code cũ không bị break — nếu liên quan]

---

## PLAN — làm trước khi code

Liệt kê:

1. File tạo mới — đường dẫn đầy đủ + mục đích
2. File cần sửa — đường dẫn + sửa ở đâu (mô tả, không paste code)
3. Thứ tự thực hiện — file nào trước, phụ thuộc gì
4. Rủi ro — file nào có thể bị tác động ngoài ý muốn

Chờ tôi confirm plan trước khi bắt đầu code.
```

---

## Quy tắc viết prompt

```
✦ CONTEXT:  chỉ giữ thông tin AI không tự biết được
✦ TASK:     đủ rõ để AI không phải đoán scope
✦ RULES:    giới hạn những gì AI hay tự ý làm sai
✦ DONE:     checklist cụ thể, không chung chung
✦ PLAN:     luôn có — không bỏ qua dù task nhỏ

✦ Không lặp lại thông tin đã có trong CLAUDE.md
✦ Không giải thích những gì AI tự suy luận được từ reference
✦ [PASTE: ...] cho chỗ nào người dùng chưa cung cấp
✦ Gọn hơn tốt hơn — mỗi dòng phải có lý do tồn tại
```

---

## Checklist trước khi xuất prompt

```
□ Đã có reference code hoặc pattern rõ ràng chưa?
  → Chưa có → nhắc người dùng paste vào trước khi dùng prompt

□ Có [PASTE: ...] nào còn trống không?
  → Liệt kê rõ những chỗ cần điền trước khi gửi Codex

□ PLAN section có ở cuối không?
  → Bắt buộc phải có

□ Prompt có lặp lại thông tin trong CLAUDE.md không?
  → Nếu có → xóa bỏ
```

---

## Output format

Xuất ra:
1. File `prompt-{tên-task}.md` — prompt hoàn chỉnh
2. Danh sách `[PASTE: ...]` còn thiếu — để người dùng điền trước khi dùng
