-- Original supplementary exercises for the HSK 1–3 lessons.
CREATE TEMP TABLE hsk_practice_seed (
    question_key text PRIMARY KEY, lesson_key text NOT NULL, item_key text,
    skill text NOT NULL, question_type text NOT NULL, stimulus_text text,
    prompt jsonb NOT NULL, answer jsonb NOT NULL, explanation text NOT NULL
) ON COMMIT DROP;

INSERT INTO hsk_practice_seed VALUES
    ('hsk3-practice-H1-01-grammar', 'H1-01', 'hsk3-grammar-1-01', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我和小王是同学，___都在这里学汉语。","options":[{"id":"a","text":"我们"},{"id":"b","text":"你们"}]}', '{"optionId":"a"}', '我们 bao gồm người nói và người cùng nhóm, ở đây là Tiểu Vương.'),
    ('hsk3-practice-H1-02-grammar', 'H1-02', 'hsk3-grammar-1-02', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你家___几个人？","options":[{"id":"b","text":"是"},{"id":"a","text":"有"}]}', '{"optionId":"a"}', '有 hỏi số người trong gia đình.'),
    ('hsk3-practice-H1-03-grammar', 'H1-03', 'hsk3-grammar-1-03', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我有___本书。","options":[{"id":"a","text":"两"},{"id":"b","text":"二"}]}', '{"optionId":"a"}', 'Dùng 两 trước lượng từ 本.'),
    ('hsk3-practice-H1-04-grammar', 'H1-04', 'hsk3-grammar-1-05', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"今天是六月十___。","options":[{"id":"b","text":"岁"},{"id":"a","text":"号"}]}', '{"optionId":"a"}', '号 đứng sau số để chỉ ngày trong tháng.'),
    ('hsk3-practice-H1-05-grammar', 'H1-05', 'hsk3-grammar-1-07', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"他___吃饭呢。","options":[{"id":"a","text":"正在"},{"id":"b","text":"非常"}]}', '{"optionId":"a"}', '正在 diễn tả hành động đang diễn ra.'),
    ('hsk3-practice-H1-06-grammar', 'H1-06', 'hsk3-grammar-1-09', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"老师___学生都在教室里。","options":[{"id":"b","text":"对"},{"id":"a","text":"和"}]}', '{"optionId":"a"}', '和 nối hai danh từ làm chủ ngữ.'),
    ('hsk3-practice-H1-07-grammar', 'H1-07', 'hsk3-grammar-1-10', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"她学过汉语，所以___说一点儿汉语。","options":[{"id":"a","text":"会"},{"id":"b","text":"在"}]}', '{"optionId":"a"}', '会 chỉ kỹ năng đã học.'),
    ('hsk3-practice-H1-08-grammar', 'H1-08', 'hsk3-grammar-1-12', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我昨天___吃早饭。","options":[{"id":"b","text":"不"},{"id":"a","text":"没"}]}', '{"optionId":"a"}', '没 phủ định việc trong quá khứ.'),
    ('hsk3-practice-H1-09-grammar', 'H1-09', 'hsk3-grammar-1-14', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"这件衣服___钱？","options":[{"id":"a","text":"多少"},{"id":"b","text":"怎么样"}]}', '{"optionId":"a"}', '多少 hỏi một lượng chưa biết, ở đây là giá.'),
    ('hsk3-practice-H1-10-grammar', 'H1-10', 'hsk3-grammar-1-16', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"书在桌子___。","options":[{"id":"b","text":"个"},{"id":"a","text":"上"}]}', '{"optionId":"a"}', '上 đứng sau danh từ để chỉ ở trên.'),
    ('hsk3-practice-H1-11-grammar', 'H1-11', 'hsk3-grammar-1-18', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"他坐地铁___学校。","options":[{"id":"a","text":"去"},{"id":"b","text":"会"}]}', '{"optionId":"a"}', '坐地铁 đi trước 去 để nói phương tiện.'),
    ('hsk3-practice-H1-12-grammar', 'H1-12', 'hsk3-grammar-1-20', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我喜欢看书，她___喜欢看书。","options":[{"id":"b","text":"才"},{"id":"a","text":"也"}]}', '{"optionId":"a"}', '也 nêu điểm giống nhau giữa hai người.'),
    ('hsk3-practice-H1-13-grammar', 'H1-13', 'hsk3-grammar-1-22', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"今天___冷，我要穿两件衣服。","options":[{"id":"a","text":"真"},{"id":"b","text":"只"}]}', '{"optionId":"a"}', '真 đứng trước tính từ để nhấn mạnh nhận xét.'),
    ('hsk3-practice-H1-14-grammar', 'H1-14', 'hsk3-grammar-1-25', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你今天去___去医院？","options":[{"id":"b","text":"没"},{"id":"a","text":"不"}]}', '{"optionId":"a"}', 'Dùng 去不去 để hỏi có đi hay không.'),
    ('hsk3-practice-H1-15-grammar', 'H1-15', 'hsk3-grammar-1-27', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"他给我___。","options":[{"id":"a","text":"一本书"},{"id":"b","text":"在学校"}]}', '{"optionId":"a"}', 'Trong câu hai tân ngữ, vật nhận đứng sau người nhận.'),
    ('hsk3-practice-H1-16-grammar', 'H1-16', 'hsk3-grammar-1-28', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我们一起去吃饭___！","options":[{"id":"b","text":"吗"},{"id":"a","text":"吧"}]}', '{"optionId":"a"}', '吧 diễn đạt lời rủ.'),
    ('hsk3-practice-H1-17-grammar', 'H1-17', 'hsk3-grammar-1-30', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"桌子上___三杯水。","options":[{"id":"a","text":"有"},{"id":"b","text":"是"}]}', '{"optionId":"a"}', '有 dùng để giới thiệu vật có mặt ở một nơi.'),
    ('hsk3-practice-H1-18-grammar', 'H1-18', 'hsk3-grammar-1-32', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我想要那件红色___衣服。","options":[{"id":"b","text":"得"},{"id":"a","text":"的"}]}', '{"optionId":"a"}', '的 nối phần miêu tả màu với danh từ.'),
    ('hsk3-practice-H1-19-grammar', 'H1-19', 'hsk3-grammar-1-34', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"他___学校学习。","options":[{"id":"a","text":"在"},{"id":"b","text":"对"}]}', '{"optionId":"a"}', '在 đưa vào địa điểm diễn ra việc học.'),
    ('hsk3-practice-H1-20-grammar', 'H1-20', 'hsk3-grammar-1-35', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你想买___本书？","options":[{"id":"b","text":"谁"},{"id":"a","text":"哪"}]}', '{"optionId":"a"}', '哪 đứng trước lượng từ để hỏi chọn quyển nào.'),
    ('hsk3-practice-H1-21-grammar', 'H1-21', 'hsk3-grammar-1-36', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我去商店___水。","options":[{"id":"a","text":"买"},{"id":"b","text":"会"}]}', '{"optionId":"a"}', '买 nước là mục đích của việc đến cửa hàng.'),
    ('hsk3-practice-H2-01-grammar', 'H2-01', 'hsk3-grammar-2-01', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你先休息___，我们五分钟后再走。","options":[{"id":"b","text":"来"},{"id":"a","text":"休息"}]}', '{"optionId":"a"}', 'Lặp động từ hai âm tiết tạo 休息休息, nghĩa là nghỉ một lát.'),
    ('hsk3-practice-H2-02-grammar', 'H2-02', 'hsk3-grammar-2-04', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"请___左走，学校就在前面。","options":[{"id":"a","text":"往"},{"id":"b","text":"给"}]}', '{"optionId":"a"}', '往 chỉ hướng di chuyển.'),
    ('hsk3-practice-H2-03-grammar', 'H2-03', 'hsk3-grammar-2-08', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你以前去___上海吗？","options":[{"id":"b","text":"着"},{"id":"a","text":"过"}]}', '{"optionId":"a"}', '过 chỉ trải nghiệm trong quá khứ.'),
    ('hsk3-practice-H2-04-grammar', 'H2-04', 'hsk3-grammar-2-11', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我已经写___作业了。","options":[{"id":"a","text":"完"},{"id":"b","text":"次"}]}', '{"optionId":"a"}', '完 đứng sau 写 để nêu kết quả hoàn thành.'),
    ('hsk3-practice-H2-05-grammar', 'H2-05', 'hsk3-grammar-2-14', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"这件衣服比那件贵三___钱。","options":[{"id":"b","text":"条"},{"id":"a","text":"块"}]}', '{"optionId":"a"}', '块 là đơn vị tiền trong khẩu ngữ.'),
    ('hsk3-practice-H2-06-grammar', 'H2-06', 'hsk3-grammar-2-18', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你喝茶___喝咖啡？","options":[{"id":"a","text":"还是"},{"id":"b","text":"又"}]}', '{"optionId":"a"}', '还是 nối hai lựa chọn trong câu hỏi.'),
    ('hsk3-practice-H2-07-grammar', 'H2-07', 'hsk3-grammar-2-19', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"Điền từ diễn tả “sắp”: 电影___开始了，我们快进去吧。","options":[{"id":"b","text":"已经"},{"id":"a","text":"就要"}]}', '{"optionId":"a"}', '就要…了 cho biết việc sắp xảy ra.'),
    ('hsk3-practice-H2-08-grammar', 'H2-08', 'hsk3-grammar-2-21', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"门口站___一个人。","options":[{"id":"a","text":"着"},{"id":"b","text":"过"}]}', '{"optionId":"a"}', '着 chỉ trạng thái đang tồn tại tại một nơi.'),
    ('hsk3-practice-H2-09-grammar', 'H2-09', 'hsk3-grammar-2-22', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"他跑___很快。","options":[{"id":"b","text":"地"},{"id":"a","text":"得"}]}', '{"optionId":"a"}', '得 nối động từ với bổ ngữ chỉ cách thức.'),
    ('hsk3-practice-H2-10-grammar', 'H2-10', 'hsk3-grammar-2-24', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"虽然下雨，___我们还是去了。","options":[{"id":"a","text":"但是"},{"id":"b","text":"所以"}]}', '{"optionId":"a"}', '但是 nối vế trái với điều được dự đoán.'),
    ('hsk3-practice-H2-11-grammar', 'H2-11', 'hsk3-grammar-2-27', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"她慢慢___写下自己的名字。","options":[{"id":"b","text":"得"},{"id":"a","text":"地"}]}', '{"optionId":"a"}', '地 nối trạng ngữ chỉ cách thức với động từ.'),
    ('hsk3-practice-H2-12-grammar', 'H2-12', 'hsk3-grammar-2-25', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"老师请我们___一下。","options":[{"id":"a","text":"等"},{"id":"b","text":"的"}]}', '{"optionId":"a"}', '我们 là đối tượng của 请 và là chủ thể của 等.'),
    ('hsk3-practice-H3-01-grammar', 'H3-01', 'hsk3-grammar-3-02', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"请把箱子放___门口。","options":[{"id":"b","text":"向"},{"id":"a","text":"在"}]}', '{"optionId":"a"}', 'Sau 放 trong cấu trúc này, 在 nêu vị trí của vật.'),
    ('hsk3-practice-H3-02-grammar', 'H3-02', 'hsk3-grammar-3-03', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"如果不舒服，你___休息一下。","options":[{"id":"a","text":"应该"},{"id":"b","text":"关于"}]}', '{"optionId":"a"}', '应该 đứng trước động từ để đưa lời khuyên.'),
    ('hsk3-practice-H3-03-grammar', 'H3-03', 'hsk3-grammar-3-05', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你有事___，我们就改时间。","options":[{"id":"b","text":"极了"},{"id":"a","text":"的话"}]}', '{"optionId":"a"}', '的话 đánh dấu điều kiện ở cuối vế.'),
    ('hsk3-practice-H3-04-grammar', 'H3-04', 'hsk3-grammar-3-07', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"大家先看这份表，___讨论。","options":[{"id":"a","text":"然后"},{"id":"b","text":"或者"}]}', '{"optionId":"a"}', '然后 nối các bước theo thứ tự.'),
    ('hsk3-practice-H3-05-grammar', 'H3-05', 'hsk3-grammar-3-13', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"这个字太小，我看___清楚。","options":[{"id":"b","text":"过"},{"id":"a","text":"不"}]}', '{"optionId":"a"}', '看不清楚 là bổ ngữ khả năng dạng phủ định.'),
    ('hsk3-practice-H3-06-grammar', 'H3-06', 'hsk3-grammar-3-14', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"他___听音乐，___做饭。","options":[{"id":"a","text":"一边 / 一边"},{"id":"b","text":"只有 / 才"}]}', '{"optionId":"a"}', '一边…一边… nối hai hành động đồng thời.'),
    ('hsk3-practice-H3-07-grammar', 'H3-07', 'hsk3-grammar-3-18', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"等了半小时，我饿___了。","options":[{"id":"b","text":"最"},{"id":"a","text":"坏"}]}', '{"optionId":"a"}', '饿坏了 nhấn mạnh mức độ rất đói.'),
    ('hsk3-practice-H3-08-grammar', 'H3-08', 'hsk3-grammar-3-20', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"除了米饭___，我们还点了面。","options":[{"id":"a","text":"以外"},{"id":"b","text":"而且"}]}', '{"optionId":"a"}', '除了…以外 đặt trước thông tin được bổ sung.'),
    ('hsk3-practice-H3-09-grammar', 'H3-09', 'hsk3-grammar-3-23', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我昨天太忙了，一口水___没喝。","options":[{"id":"b","text":"更"},{"id":"a","text":"也"}]}', '{"optionId":"a"}', '一…也没… nhấn mạnh hoàn toàn không.'),
    ('hsk3-practice-H3-10-grammar', 'H3-10', 'hsk3-grammar-3-26', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"___下周一起，地铁站六点开门。","options":[{"id":"a","text":"从"},{"id":"b","text":"向"}]}', '{"optionId":"a"}', '从…起 xác định mốc bắt đầu.'),
    ('hsk3-practice-H3-11-grammar', 'H3-11', 'hsk3-grammar-3-29', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"外面很冷，___公园里还是有很多人。","options":[{"id":"b","text":"为了"},{"id":"a","text":"可是"}]}', '{"optionId":"a"}', '可是 chuyển sang điều trái dự đoán.'),
    ('hsk3-practice-H3-12-grammar', 'H3-12', 'hsk3-grammar-3-31', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"我和姐姐跑得___快。","options":[{"id":"a","text":"一样"},{"id":"b","text":"一边"}]}', '{"optionId":"a"}', '一样 trước tính từ để nêu mức độ bằng nhau.'),
    ('hsk3-practice-H3-13-grammar', 'H3-13', 'hsk3-grammar-3-34', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"___这种天气下，最好不要上山。","options":[{"id":"b","text":"对"},{"id":"a","text":"在"}]}', '{"optionId":"a"}', '在……下 nêu hoàn cảnh để đưa ra lời khuyên.'),
    ('hsk3-practice-H3-14-grammar', 'H3-14', 'hsk3-grammar-3-36', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"你___解决这个问题？","options":[{"id":"a","text":"怎样"},{"id":"b","text":"任何"}]}', '{"optionId":"a"}', '怎样 hỏi cách thực hiện việc.'),
    ('hsk3-practice-H3-15-grammar', 'H3-15', 'hsk3-grammar-3-39', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"商店里___有三十件这样的衣服。","options":[{"id":"b","text":"却"},{"id":"a","text":"大概"}]}', '{"optionId":"a"}', '大概 đặt trước thông tin ước lượng.'),
    ('hsk3-practice-H3-16-grammar', 'H3-16', 'hsk3-grammar-3-41', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"___认真复习，就能记住这些字。","options":[{"id":"a","text":"只要"},{"id":"b","text":"只有"}]}', '{"optionId":"a"}', '只要…就… nêu điều kiện đủ.'),
    ('hsk3-practice-H3-17-grammar', 'H3-17', 'hsk3-grammar-3-43', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"大家到齐了，该出发___。","options":[{"id":"b","text":"过"},{"id":"a","text":"了"}]}', '{"optionId":"a"}', '该…了 nói đã đến lúc làm việc gì.'),
    ('hsk3-practice-H3-18-grammar', 'H3-18', 'hsk3-grammar-3-45', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"___，我早就知道这件事了。","options":[{"id":"a","text":"其实"},{"id":"b","text":"差不多"}]}', '{"optionId":"a"}', '其实 đưa ra sự thật có thể khác điều người nghe nghĩ.'),
    ('hsk3-practice-H3-19-grammar', 'H3-19', 'hsk3-grammar-3-46', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"这家店看起来___安静。","options":[{"id":"b","text":"把"},{"id":"a","text":"很"}]}', '{"optionId":"a"}', '看起来 có thể đi với cụm tính từ để nói ấn tượng.'),
    ('hsk3-practice-H3-20-grammar', 'H3-20', 'hsk3-grammar-3-47', 'GRAMMAR', 'SINGLE_CHOICE', NULL, '{"text":"自行车___雨淋湿了。","options":[{"id":"a","text":"被"},{"id":"b","text":"把"}]}', '{"optionId":"a"}', '被 đưa vào tác nhân của hành động, chủ ngữ chịu tác động.'),
    ('hsk3-practice-H1-02-listening', 'H1-02', NULL, 'LISTENING', 'SINGLE_CHOICE', '我家有四个人。爸爸和妈妈在家，哥哥今天上班。', '{"text":"Có mấy người trong gia đình?","options":[{"id":"a","text":"Bốn"},{"id":"b","text":"Ba"},{"id":"c","text":"Hai"}]}', '{"optionId":"a"}', '四个人 nghĩa là bốn người.'),
    ('hsk3-practice-H1-05-listening', 'H1-05', NULL, 'LISTENING', 'SINGLE_CHOICE', '今天上午我八点上课。下午三点，我去商店买水果。', '{"text":"Người nói đi mua trái cây lúc nào?","options":[{"id":"b","text":"Tám giờ sáng"},{"id":"c","text":"Ba giờ sáng"},{"id":"a","text":"Ba giờ chiều"}]}', '{"optionId":"a"}', '下午三点 nghĩa là ba giờ chiều.'),
    ('hsk3-practice-H1-10-reading', 'H1-10', NULL, 'READING', 'SINGLE_CHOICE', '小雨的猫在桌子下面。桌子上有一本书和一个杯子。', '{"text":"Con mèo ở đâu?","options":[{"id":"c","text":"Trong nhà bếp"},{"id":"a","text":"Dưới bàn"},{"id":"b","text":"Trên bàn"}]}', '{"optionId":"a"}', '桌子下面 nghĩa là dưới bàn.'),
    ('hsk3-practice-H1-13-reading', 'H1-13', NULL, 'READING', 'SINGLE_CHOICE', '今天下雨，很冷。小李不去公园了，他想在家看书。', '{"text":"Tiểu Lý định làm gì?","options":[{"id":"a","text":"Ở nhà đọc sách"},{"id":"b","text":"Ra công viên"},{"id":"c","text":"Đi mua sách"}]}', '{"optionId":"a"}', '在家看书 nghĩa là đọc sách ở nhà.'),
    ('hsk3-practice-H1-15-writing', 'H1-15', NULL, 'WRITING', 'HANZI_INPUT', NULL, '{"text":"Điền một chữ để nói bây giờ là ba giờ: 现___三点。"}', '{"text":"在"}', '现在 chỉ hiện tại, 三点 là ba giờ.'),
    ('hsk3-practice-H1-19-writing', 'H1-19', NULL, 'WRITING', 'HANZI_INPUT', NULL, '{"text":"Điền một chữ: 我八点上___，十二点下课。"}', '{"text":"课"}', '上课 là vào học, 下课 là tan học.'),
    ('hsk3-practice-H2-02-listening', 'H2-02', NULL, 'LISTENING', 'SINGLE_CHOICE', '女：去图书馆怎么走？男：从这儿往右走，图书馆在学校旁边。', '{"text":"Rẽ theo hướng nào để đến thư viện?","options":[{"id":"a","text":"Phải"},{"id":"b","text":"Trái"},{"id":"c","text":"Đi thẳng"}]}', '{"optionId":"a"}', '往右走 nghĩa là đi về phía bên phải.'),
    ('hsk3-practice-H2-07-listening', 'H2-07', NULL, 'LISTENING', 'SINGLE_CHOICE', '女：你给妈妈买生日礼物了吗？男：还没有。她喜欢喝茶，我明天想给她买点儿茶。', '{"text":"Người nam định tặng gì?","options":[{"id":"b","text":"Cốc"},{"id":"c","text":"Bánh sinh nhật"},{"id":"a","text":"Trà"}]}', '{"optionId":"a"}', '男 nói 明天想给她买点儿茶.'),
    ('hsk3-practice-H2-09-reading', 'H2-09', NULL, 'READING', 'SINGLE_CHOICE', '小周上个星期跑步以后腿疼。这两天他没有跑步，只在家休息。今天他的腿好多了。', '{"text":"Vì sao Tiểu Châu nghỉ chạy?","options":[{"id":"c","text":"Vì phải đi học"},{"id":"a","text":"Vì bị đau chân"},{"id":"b","text":"Vì không thích chạy"}]}', '{"optionId":"a"}', 'Đoạn đầu cho biết chân đau sau khi chạy.'),
    ('hsk3-practice-H2-12-reading', 'H2-12', NULL, 'READING', 'SINGLE_CHOICE', '王老师星期天上午有事。她请学生下午两点来学校，因为那时她已经回来了。', '{"text":"Học sinh nên đến trường lúc nào?","options":[{"id":"a","text":"Hai giờ chiều Chủ nhật"},{"id":"b","text":"Hai giờ sáng Chủ nhật"},{"id":"c","text":"Chiều thứ Bảy"}]}', '{"optionId":"a"}', '下午两点 là hai giờ chiều và ngữ cảnh là Chủ nhật.'),
    ('hsk3-practice-H2-04-writing', 'H2-04', NULL, 'WRITING', 'HANZI_INPUT', NULL, '{"text":"Điền một chữ để nói đã làm xong: 我已经做___作业了。"}', '{"text":"完"}', '完 là bổ ngữ kết quả hoàn thành.'),
    ('hsk3-practice-H2-11-writing', 'H2-11', NULL, 'WRITING', 'HANZI_INPUT', NULL, '{"text":"Điền một chữ: 他每天都来得很___，七点就到学校了。"}', '{"text":"早"}', '早 chỉ việc đến sớm.'),
    ('hsk3-practice-H3-03-listening', 'H3-03', NULL, 'LISTENING', 'SINGLE_CHOICE', '男：明天下午的车还有票吗？女：三点那班没有了，五点的还有。男：那我改坐五点的吧。', '{"text":"Người nam chọn chuyến lúc mấy giờ?","options":[{"id":"a","text":"Năm giờ"},{"id":"b","text":"Ba giờ"},{"id":"c","text":"Hai giờ"}]}', '{"optionId":"a"}', '改坐五点的 là đổi sang chuyến năm giờ.'),
    ('hsk3-practice-H3-18-listening', 'H3-18', NULL, 'LISTENING', 'SINGLE_CHOICE', '女：我的电脑坏了，今天不能把文件发给您。男：没关系，明天开会以前发给我就行。', '{"text":"Hạn gửi tài liệu là khi nào?","options":[{"id":"b","text":"Ngay trong hôm nay"},{"id":"c","text":"Sau cuộc họp ngày mai"},{"id":"a","text":"Trước cuộc họp ngày mai"}]}', '{"optionId":"a"}', '明天开会以前 nghĩa là trước cuộc họp ngày mai.'),
    ('hsk3-practice-H3-10-reading', 'H3-10', NULL, 'READING', 'SINGLE_CHOICE', '小周出发前把药和雨伞放进行李箱。到了车站，他才发现车票还在家。他给妹妹打电话，请她把车票送过来。', '{"text":"Tiểu Châu nhờ em gái mang gì tới?","options":[{"id":"c","text":"Ô"},{"id":"a","text":"Vé xe"},{"id":"b","text":"Thuốc"}]}', '{"optionId":"a"}', '请她把车票送过来 nghĩa là nhờ em gái mang vé tới.'),
    ('hsk3-practice-H3-16-reading', 'H3-16', NULL, 'READING', 'SINGLE_CHOICE', '学校的阅读活动要做三天。学生可以选自己喜欢的书，最后一天和同学分享。只要能说清楚书的内容，就可以参加。', '{"text":"Muốn tham gia cần đáp ứng điều kiện nào?","options":[{"id":"a","text":"Trình bày rõ nội dung sách"},{"id":"b","text":"Đọc cùng một quyển với cả lớp"},{"id":"c","text":"Viết bài trong đủ ba ngày"}]}', '{"optionId":"a"}', '只要能说清楚书的内容 nêu điều kiện tham gia.'),
    ('hsk3-practice-H3-01-writing', 'H3-01', NULL, 'WRITING', 'HANZI_INPUT', NULL, '{"text":"Điền một chữ để hoàn thành câu yêu cầu: 请___这些书放在桌子上。"}', '{"text":"把"}', '把 đưa đối tượng lên trước động từ và nơi đặt.'),
    ('hsk3-practice-H3-11-writing', 'H3-11', NULL, 'WRITING', 'HANZI_INPUT', NULL, '{"text":"Điền một chữ: 这件衣服不但好看，___且很便宜。"}', '{"text":"而"}', '不但…而且… dùng để bổ sung thêm một đặc điểm.');

INSERT INTO stimulus_version (external_id, version_no, kind, text_content)
SELECT question_key, 1, skill, stimulus_text
FROM hsk_practice_seed
WHERE stimulus_text IS NOT NULL;

INSERT INTO question (external_id)
SELECT question_key FROM hsk_practice_seed;

INSERT INTO question_version (
    question_id, version_no, skill, type, prompt, answer_key, explanation,
    stimulus_version_id, review_status, source_metadata
)
SELECT question.id, 1, seed.skill, seed.question_type, seed.prompt, seed.answer, seed.explanation,
    stimulus.id, 'APPROVED', jsonb_build_object('source', 'ChineseLearning original exercises', 'lessonKey', seed.lesson_key)
FROM hsk_practice_seed seed
JOIN question ON question.external_id = seed.question_key
LEFT JOIN stimulus_version stimulus ON stimulus.external_id = seed.question_key AND stimulus.version_no = 1;

INSERT INTO question_item (question_version_id, item_id)
SELECT version.id, item.id
FROM hsk_practice_seed seed
JOIN question ON question.external_id = seed.question_key
JOIN question_version version ON version.question_id = question.id AND version.version_no = 1
JOIN knowledge_item item ON item.external_id = seed.item_key;

-- Attach authored questions to the matching edition when a CMS release is published.
CREATE FUNCTION attach_hsk_practice_release(release_id uuid) RETURNS void
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO question_lesson (question_version_id, lesson_id)
    SELECT version.id, lesson.id
    FROM content_release release
    JOIN lesson ON lesson.cms_batch_id = release.batch_id
    JOIN hsk_level level ON level.id = lesson.level_id
    JOIN question_version version
        ON release.scope_key = concat('HSK', level.level_no, ':', version.skill)
        AND version.source_metadata ->> 'lessonKey' = split_part(lesson.external_id, ':', -1)
    JOIN question ON question.id = version.question_id AND question.external_id LIKE 'hsk3-practice-%'
    WHERE release.id = release_id AND release.status = 'ACTIVE'
    ON CONFLICT DO NOTHING;

    INSERT INTO release_question (release_id, question_version_id)
    SELECT DISTINCT release.id, version.id
    FROM content_release release
    JOIN lesson ON lesson.cms_batch_id = release.batch_id
    JOIN hsk_level level ON level.id = lesson.level_id
    JOIN question_lesson link ON link.lesson_id = lesson.id
    JOIN question_version version ON version.id = link.question_version_id
        AND release.scope_key = concat('HSK', level.level_no, ':', version.skill)
    JOIN question ON question.id = version.question_id AND question.external_id LIKE 'hsk3-practice-%'
    WHERE release.id = release_id AND release.status = 'ACTIVE'
    ON CONFLICT DO NOTHING;
END;
$$;

CREATE FUNCTION attach_hsk_practice_on_release() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    PERFORM attach_hsk_practice_release(NEW.id);
    RETURN NEW;
END;
$$;

CREATE TRIGGER attach_hsk_practice_on_release
AFTER INSERT OR UPDATE OF status ON content_release
FOR EACH ROW
WHEN (NEW.status = 'ACTIVE' AND NEW.batch_id IS NOT NULL)
EXECUTE FUNCTION attach_hsk_practice_on_release();

DO $$
BEGIN
    PERFORM attach_hsk_practice_release(id)
    FROM content_release
    WHERE status = 'ACTIVE' AND batch_id IS NOT NULL;
END;
$$;
