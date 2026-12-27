-- One original exercise for each remaining syllabus grammar card.
WITH seed (item_key, prompt, explanation) AS (
    VALUES
        ('hsk3-grammar-1-04', '{"text":"我有三___书。","options":[{"id":"a","text":"本"},{"id":"b","text":"只"}]}', '本 là lượng từ cho sách.'),
        ('hsk3-grammar-1-06', '{"text":"我妹妹今年八___。","options":[{"id":"b","text":"点"},{"id":"a","text":"岁"}]}', '岁 là đơn vị chỉ tuổi.'),
        ('hsk3-grammar-1-08', '{"text":"我们明天八点上___，老师会在教室等我们。","options":[{"id":"a","text":"课"},{"id":"b","text":"班"}]}', '学生上课 là học sinh vào học.'),
        ('hsk3-grammar-1-11', '{"text":"Chọn câu có vị ngữ là cụm động từ.","options":[{"id":"b","text":"姐姐很高兴。"},{"id":"a","text":"姐姐在学校看书。"}]}', '在学校看书 mô tả hành động.'),
        ('hsk3-grammar-1-13', '{"text":"Tôi ăn cơm rồi. 我吃饭___。","options":[{"id":"a","text":"了"},{"id":"b","text":"吗"}]}', '了 diễn đạt việc đã xảy ra; 吗 dùng để hỏi.'),
        ('hsk3-grammar-1-15', '{"text":"Chọn câu có số tuổi trực tiếp làm vị ngữ.","options":[{"id":"b","text":"他是老师。"},{"id":"a","text":"他二十岁。"}]}', '二十岁 làm vị ngữ trong câu thứ nhất.'),
        ('hsk3-grammar-1-17', '{"text":"Chỉ hai quyển sách ở gần bạn khi nói.","options":[{"id":"a","text":"这两本书"},{"id":"b","text":"那两本书"}]}', '这 chỉ đối tượng gần người nói.'),
        ('hsk3-grammar-1-19', '{"text":"这个电影我看过两___。","options":[{"id":"b","text":"杯"},{"id":"a","text":"次"}]}', '次 chỉ số lần xem.'),
        ('hsk3-grammar-1-21', '{"text":"三个人___来了，一个也没少。","options":[{"id":"a","text":"都"},{"id":"b","text":"有些"}]}', '都 bao quát cả ba người.'),
        ('hsk3-grammar-1-23', '{"text":"Chọn câu có vị ngữ là tính từ.","options":[{"id":"b","text":"今天下雨了。"},{"id":"a","text":"今天很冷。"}]}', '冷 là tính từ; 下雨 là cụm động từ.'),
        ('hsk3-grammar-1-24', '{"text":"___是你的老师？","options":[{"id":"a","text":"谁"},{"id":"b","text":"什么"}]}', '谁 hỏi danh tính của một người.'),
        ('hsk3-grammar-1-26', '{"text":"Trước khi ngủ, tôi chúc em gái ngủ ngon. 我___妹妹说晚安。","options":[{"id":"b","text":"从"},{"id":"a","text":"对"}]}', '对 dẫn người nhận lời nói.'),
        ('hsk3-grammar-1-29', '{"text":"Chọn cụm làm tân ngữ trong câu “我看那本书。”","options":[{"id":"a","text":"那本书"},{"id":"b","text":"我看"}]}', '那本书 là vật được đọc.'),
        ('hsk3-grammar-1-31', '{"text":"Chọn cụm phương vị nghĩa là “phía sau trường”.","options":[{"id":"b","text":"在学校学习"},{"id":"a","text":"学校后面"}]}', '后面 đứng sau 学校 để chỉ phương vị.'),
        ('hsk3-grammar-1-33', '{"text":"Chọn câu có danh từ hoặc cụm danh từ làm vị ngữ.","options":[{"id":"a","text":"今天星期五。"},{"id":"b","text":"今天很热。"}]}', '星期五 đóng vai trò vị ngữ, xác định ngày.'),
        ('hsk3-grammar-2-02', '{"text":"他今天下午游了两次___。","options":[{"id":"b","text":"舞"},{"id":"a","text":"泳"}]}', '游泳 có thể tách để thêm số lần.'),
        ('hsk3-grammar-2-03', '{"text":"这道题我想___做，不用你帮忙。","options":[{"id":"a","text":"自己"},{"id":"b","text":"为什么"}]}', '自己 nhấn mạnh người nói tự làm.'),
        ('hsk3-grammar-2-05', '{"text":"Bạn đang đứng trên tầng hai và gọi bạn dưới tầng một lên chỗ mình.","options":[{"id":"b","text":"你快上去！"},{"id":"a","text":"你快上来！"}]}', '来 chỉ hướng về phía điểm nhìn của người nói.'),
        ('hsk3-grammar-2-06', '{"text":"Bạn ở trong phòng và mời người đứng ngoài cửa.","options":[{"id":"a","text":"请进来。"},{"id":"b","text":"请出去。"}]}', '进来 là đi vào phía người nói.'),
        ('hsk3-grammar-2-07', '{"text":"我十点就到机场了，朋友现在___没来。","options":[{"id":"b","text":"一起"},{"id":"a","text":"还"}]}', '还没 nói rằng việc vẫn chưa xảy ra.'),
        ('hsk3-grammar-2-09', '{"text":"请到三___门等我。","options":[{"id":"a","text":"号"},{"id":"b","text":"个"}]}', '三号门 chỉ cửa số ba; 三个门 đếm ba cửa.'),
        ('hsk3-grammar-2-10', '{"text":"我一到学校___给你打电话。","options":[{"id":"b","text":"而且"},{"id":"a","text":"就"}]}', '一…就… nói việc sau diễn ra ngay khi việc trước xảy ra.'),
        ('hsk3-grammar-2-12', '{"text":"这就是妈妈昨天买___书。","options":[{"id":"a","text":"的"},{"id":"b","text":"地"}]}', '的 nối cụm chủ–vị bổ nghĩa với danh từ.'),
        ('hsk3-grammar-2-13', '{"text":"Chọn dạng lặp của 干净.","options":[{"id":"b","text":"干净干净"},{"id":"a","text":"干干净净"}]}', 'Tính từ này có dạng lặp AABB.'),
        ('hsk3-grammar-2-15', '{"text":"妹妹比我跑___快。","options":[{"id":"a","text":"得"},{"id":"b","text":"的"}]}', '得 nối 跑 với bổ ngữ 快 trong câu so sánh.'),
        ('hsk3-grammar-2-16', '{"text":"服务员，请给我一___茶叶。","options":[{"id":"b","text":"名"},{"id":"a","text":"包"}]}', '包 đếm một gói lá trà; 名 đếm người.'),
        ('hsk3-grammar-2-17', '{"text":"他是我们班___高的学生。","options":[{"id":"a","text":"最"},{"id":"b","text":"每"}]}', '最 tạo bậc cao nhất trong nhóm.'),
        ('hsk3-grammar-2-20', '{"text":"Cách nào diễn đạt “hơn ba tiếng một chút”?","options":[{"id":"b","text":"三小时多了个"},{"id":"a","text":"三个多小时"}]}', 'Với số lẻ vượt một đơn vị thời gian, 多 đứng sau lượng từ 个.'),
        ('hsk3-grammar-2-23', '{"text":"Trong 看懂, phần nào chỉ kết quả?","options":[{"id":"a","text":"懂"},{"id":"b","text":"看"}]}', '懂 nêu kết quả “hiểu”; 看 là hành động.'),
        ('hsk3-grammar-2-26', '{"text":"你也去超市？我们___去吧。","options":[{"id":"b","text":"常常"},{"id":"a","text":"一起"}]}', '一起 nói hai người cùng đi.'),
        ('hsk3-grammar-2-28', '{"text":"桌子上放___一本书。","options":[{"id":"a","text":"着"},{"id":"b","text":"遍"}]}', '放着 mô tả vật đang được đặt ở đó.'),
        ('hsk3-grammar-2-29', '{"text":"我想___你一起去公园。","options":[{"id":"b","text":"比"},{"id":"a","text":"跟"}]}', '跟…一起 nêu người cùng tham gia.'),
        ('hsk3-grammar-2-30', '{"text":"Chọn câu trong đó “cuốn sách” là chủ ngữ chịu tác động.","options":[{"id":"a","text":"这本书已经看完了。"},{"id":"b","text":"我已经看完这本书了。"}]}', 'Câu đầu đưa cuốn sách lên đầu làm chủ ngữ; người đọc được lược đi.'),
        ('hsk3-grammar-2-31', '{"text":"我是坐地铁来___。","options":[{"id":"b","text":"得"},{"id":"a","text":"的"}]}', '是…的 nhấn mạnh cách người nói đã đến.'),
        ('hsk3-grammar-2-32', '{"text":"我昨天送___朋友一本书。","options":[{"id":"a","text":"给"},{"id":"b","text":"在"}]}', '给 xác định người nhận trong 送给.'),
        ('hsk3-grammar-2-33', '{"text":"___下雨，我们没去公园。","options":[{"id":"b","text":"所以"},{"id":"a","text":"因为"}]}', '因为 đặt trước nguyên nhân.'),
        ('hsk3-grammar-3-01', '{"text":"王阿姨是这个学校的一名工作人___。","options":[{"id":"a","text":"员"},{"id":"b","text":"子"}]}', '员 nằm trong 工作人员, nghĩa là nhân viên.'),
        ('hsk3-grammar-3-04', '{"text":"这里有危险，进去以前___戴好帽子。","options":[{"id":"b","text":"或者"},{"id":"a","text":"必须"}]}', '必须 diễn đạt yêu cầu bắt buộc.'),
        ('hsk3-grammar-3-06', '{"text":"我___到家，外面就下雨了。","options":[{"id":"a","text":"刚"},{"id":"b","text":"一直"}]}', '刚 nói hành động vừa mới xảy ra.'),
        ('hsk3-grammar-3-08', '{"text":"这是一份___学校活动的通知。","options":[{"id":"b","text":"为了"},{"id":"a","text":"关于"}]}', '关于 mở chủ đề của thông báo.'),
        ('hsk3-grammar-3-09', '{"text":"Chọn cụm đồng vị, trong đó hai phần gọi cùng một địa điểm.","options":[{"id":"a","text":"首都北京"},{"id":"b","text":"北京和上海"}]}', '首都 và 北京 cùng chỉ Bắc Kinh trong cụm này.'),
        ('hsk3-grammar-3-10', '{"text":"今天比昨天___冷。","options":[{"id":"b","text":"才"},{"id":"a","text":"更"}]}', '更 đứng trước tính từ để nói mức độ tăng.'),
        ('hsk3-grammar-3-11', '{"text":"她每天练习，说得___流利了。","options":[{"id":"a","text":"越来越"},{"id":"b","text":"不一会儿"}]}', '越来越 nêu một mức độ tăng dần theo thời gian.'),
        ('hsk3-grammar-3-12', '{"text":"这么多号码，我记不___。","options":[{"id":"b","text":"出"},{"id":"a","text":"住"}]}', '记住 nghĩa là ghi nhớ được.'),
        ('hsk3-grammar-3-15', '{"text":"Chọn cách nói “vừa cười vừa nói”.","options":[{"id":"a","text":"笑着说"},{"id":"b","text":"笑过说"}]}', '着 cho biết cười đi kèm lúc nói.'),
        ('hsk3-grammar-3-16', '{"text":"教室里走进来___学生。","options":[{"id":"b","text":"两次"},{"id":"a","text":"两个"}]}', '两个 đếm số học sinh xuất hiện.'),
        ('hsk3-grammar-3-17', '{"text":"我昨天去了医院，今天___去了。","options":[{"id":"a","text":"又"},{"id":"b","text":"一共"}]}', '又 đánh dấu hành động đã xảy ra thêm lần nữa.'),
        ('hsk3-grammar-3-19', '{"text":"Câu nào nói người ấy đã rời đi được ba ngày?","options":[{"id":"b","text":"他还要三天才离开。"},{"id":"a","text":"他离开三天了。"}]}', 'Câu đầu đếm thời gian kể từ lúc rời đi.'),
        ('hsk3-grammar-3-21', '{"text":"他骑一___自行车去上课。","options":[{"id":"a","text":"辆"},{"id":"b","text":"封"}]}', '辆 là lượng từ cho phương tiện, còn 封 dùng cho thư.'),
        ('hsk3-grammar-3-22', '{"text":"这篇课文我已经读了三___。","options":[{"id":"b","text":"页"},{"id":"a","text":"遍"}]}', '遍 đếm số lượt đọc trọn bài.'),
        ('hsk3-grammar-3-24', '{"text":"我们两次买了六张票___多少钱？","options":[{"id":"a","text":"一共"},{"id":"b","text":"马上"}]}', '一共 hỏi tổng số tiền của cả hai lần.'),
        ('hsk3-grammar-3-25', '{"text":"他写字写___很快。","options":[{"id":"b","text":"地"},{"id":"a","text":"得"}]}', 'Lặp 写 sau tân ngữ rồi nối 得 với bổ ngữ 很快.'),
        ('hsk3-grammar-3-27', '{"text":"桌子在两张床___。","options":[{"id":"a","text":"中间"},{"id":"b","text":"东方"}]}', '中间 là khoảng giữa hai vật.'),
        ('hsk3-grammar-3-28', '{"text":"周末我们可以看电影，___一起去爬山。","options":[{"id":"b","text":"所以"},{"id":"a","text":"或者"}]}', '或者 đưa ra phương án thứ hai.'),
        ('hsk3-grammar-3-30', '{"text":"在我___，现在出发太早了。","options":[{"id":"a","text":"看来"},{"id":"b","text":"上去"}]}', '在…看来 nêu góc nhìn cá nhân.'),
        ('hsk3-grammar-3-32', '{"text":"她比我___到了十分钟。","options":[{"id":"b","text":"最"},{"id":"a","text":"早"}]}', '早 đặt trước động từ, 十分钟 nêu độ chênh.'),
        ('hsk3-grammar-3-33', '{"text":"___参加比赛，他每天跑五公里。","options":[{"id":"a","text":"为了"},{"id":"b","text":"根据"}]}', '为了 đưa vào mục đích của việc luyện chạy.'),
        ('hsk3-grammar-3-35', '{"text":"Trong câu “每天练习很重要”, chủ ngữ là gì?","options":[{"id":"b","text":"很重要"},{"id":"a","text":"每天练习"}]}', 'Cụm động từ 每天练习 là hoạt động được nhận xét.'),
        ('hsk3-grammar-3-37', '{"text":"这个办法很简单，谁___能学会。","options":[{"id":"a","text":"都"},{"id":"b","text":"什么"}]}', '谁都 ở đây nghĩa là bất cứ ai cũng có thể.'),
        ('hsk3-grammar-3-38', '{"text":"Chọn câu hỏi tu từ dùng để nhắc điều cả hai đã biết.","options":[{"id":"b","text":"你什么时候答应的？"},{"id":"a","text":"你不是已经答应了吗？"}]}', '不是…吗 nhắc lại lời hứa đã có.'),
        ('hsk3-grammar-3-40', '{"text":"天空有很多云，___快下雨了。","options":[{"id":"a","text":"好像"},{"id":"b","text":"必须"}]}', '好像 nêu suy đoán dựa trên dấu hiệu quan sát được.'),
        ('hsk3-grammar-3-42', '{"text":"“见了一次面” là dạng tách của từ nào?","options":[{"id":"b","text":"完成"},{"id":"a","text":"见面"}]}', '见面 có phần động từ 见 và tân ngữ 面.'),
        ('hsk3-grammar-3-44', '{"text":"这件衣服___大___小，正合适。","options":[{"id":"a","text":"不 / 不"},{"id":"b","text":"只有 / 才"}]}', '不大不小 cho biết vừa vặn, không quá lớn hay nhỏ.')
), exercises AS (
    SELECT item.id AS item_id, item.metadata ->> 'lessonKey' AS lesson_key,
        concat('hsk3-practice-card-', seed.item_key) AS question_key, seed.prompt, seed.explanation
    FROM seed
    JOIN knowledge_item item ON item.external_id = seed.item_key
), new_questions AS (
    INSERT INTO question (external_id)
    SELECT question_key FROM exercises
    RETURNING id, external_id
), new_versions AS (
    INSERT INTO question_version (
        question_id, version_no, skill, type, prompt, answer_key, explanation, review_status, source_metadata
    )
    SELECT question.id, 1, 'GRAMMAR', 'SINGLE_CHOICE', exercise.prompt::jsonb, '{"optionId":"a"}'::jsonb,
        exercise.explanation, 'APPROVED',
        jsonb_build_object('source', 'ChineseLearning original exercises', 'lessonKey', exercise.lesson_key)
    FROM exercises exercise
    JOIN new_questions question ON question.external_id = exercise.question_key
    RETURNING id, question_id
)
INSERT INTO question_item (question_version_id, item_id)
SELECT version.id, exercise.item_id
FROM new_versions version
JOIN new_questions question ON question.id = version.question_id
JOIN exercises exercise ON exercise.question_key = question.external_id;

DO $$
BEGIN
    PERFORM attach_hsk_practice_release(id)
    FROM content_release
    WHERE status = 'ACTIVE' AND batch_id IS NOT NULL;
END;
$$;
