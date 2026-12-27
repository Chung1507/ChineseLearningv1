-- HSK 3.0 exam syllabus (November 2025), grammar tables for levels 1–3.
-- https://download.chinesetest.cn/newhsk-site/Syllabus/H_DG_1110.pdf#page=383
-- Cards group related points. Vietnamese explanations and lesson assignments are authored for this app.
WITH syllabus(lesson_key, item_key, pattern, meaning) AS (
    VALUES
        ('H1-01', 'hsk3-grammar-1-01', '小—；人称代词', 'Dùng 小 trước họ để gọi thân mật. 我、你、您、他、她、它 chỉ người hoặc vật; 大家 chỉ mọi người.'),
        ('H1-02', 'hsk3-grammar-1-02', '—们；是；有 / 没有', '们 tạo dạng số nhiều như 我们、你们、他们、她们、它们. 是 nối hai vế đồng nhất hoặc phân loại; 有 và 没有 nêu có hay không có.'),
        ('H1-03', 'hsk3-grammar-1-03', '零、一、二 / 两、三…十、百、千、半', '二 dùng khi đếm và đọc số; 两 thường đứng trước lượng từ. Ví dụ 二十二 và 两个人.'),
        ('H1-03', 'hsk3-grammar-1-04', '本、个、家、口、块、件、只、元、杯', 'Chọn lượng từ theo vật được đếm. 本 dùng với sách, 家 với cửa hàng, 口 với thành viên gia đình, 杯 với một cốc đồ uống.'),
        ('H1-04', 'hsk3-grammar-1-05', '第 + 数词；日 / 号；年、月、星期', '第 chỉ thứ tự. Đọc ngày tháng từ đơn vị lớn đến nhỏ; 日 thiên về văn viết, 号 thường gặp khi nói.'),
        ('H1-05', 'hsk3-grammar-1-06', '岁、点、分、年、天；时间词作状语', '岁 chỉ tuổi; 点、分 chỉ giờ và phút. Đặt mốc thời gian trước động từ, như 我八点上课.'),
        ('H1-05', 'hsk3-grammar-1-07', '在 / 正在 + V (+ 呢)；V + 呢', 'Chỉ việc đang diễn ra. Khi ngữ cảnh đã rõ, 呢 cuối câu cũng có thể báo hành động đang tiếp tục.'),
        ('H1-06', 'hsk3-grammar-1-08', '上 / 下课、上 / 下班；动宾短语', 'Những tổ hợp này gồm động từ và đối tượng, ví dụ 上课 và 下班. 睡觉、说话、看病、生病 cũng là các từ có thể tách trong một số cấu trúc.'),
        ('H1-06', 'hsk3-grammar-1-09', '名词 + 和 + 名词；联合短语', '和 nối từ hoặc cụm từ trong cùng vai trò. Ví dụ 老师和学生.'),
        ('H1-07', 'hsk3-grammar-1-10', '会、能、可以 + V', '会 nói về kỹ năng, 能 nói về khả năng hoặc điều kiện, 可以 thường nêu sự cho phép.'),
        ('H1-07', 'hsk3-grammar-1-11', '动词谓语句；主谓短语', 'Động từ hoặc cụm động từ có thể làm vị ngữ. Một cụm chủ–vị có chủ thể riêng, như 老师来了.'),
        ('H1-08', 'hsk3-grammar-1-12', '想 / 要 + V；不 / 没（有） / 不要', '想 nêu mong muốn, 要 nêu ý định. 不 phủ định thông thường, 没 phủ định việc đã xảy ra hoặc sự sở hữu, 不要 dùng để ngăn làm gì.'),
        ('H1-08', 'hsk3-grammar-1-13', 'V + 了；句末 了', '了 sau động từ đánh dấu sự việc hoàn tất; 了 cuối câu có thể báo tình huống đã thay đổi.'),
        ('H1-09', 'hsk3-grammar-1-14', '多、多少、几；钱数表达', 'Dùng 多 để hỏi mức độ, 多少 hoặc 几 để hỏi số lượng. Khi nói giá, 块 có thể thay cho 元 trong khẩu ngữ.'),
        ('H1-09', 'hsk3-grammar-1-15', '数词或数量短语作谓语', 'Số đếm hoặc cụm số lượng có thể đứng làm vị ngữ trong câu chỉ tuổi, giờ hoặc giá, như 她十八岁.'),
        ('H1-10', 'hsk3-grammar-1-16', '上、下、里、外、前、后；—边', 'Đặt từ chỉ phương vị sau danh từ, như 桌子上 và 门外. 边 tạo các từ như 里边.'),
        ('H1-10', 'hsk3-grammar-1-17', '这、那；这儿 / 这里、那儿 / 那里', 'Các đại từ này chỉ vật hoặc nơi gần và xa. 这些、那些 chỉ nhiều đối tượng; 这个、那个 chỉ một đối tượng.'),
        ('H1-11', 'hsk3-grammar-1-18', '在 + 时间 / 地点；跟随动作的连动句', '在 dẫn mốc thời gian hoặc nơi thực hiện việc. Hai động từ có thể nối tiếp để nêu cách thức, như 坐车去学校.'),
        ('H1-11', 'hsk3-grammar-1-19', '动词 + 动量补语', 'Đặt lượng từ chỉ số lần sau động từ, như 看一次.'),
        ('H1-12', 'hsk3-grammar-1-20', '也、还、再；并列复句', '也 nêu điểm tương tự, 还 thêm một việc, 再 nêu lần lặp sau đó. Có thể nối hai vế song song bằng 也 hoặc 还, hoặc đặt cạnh nhau khi quan hệ đã rõ.'),
        ('H1-12', 'hsk3-grammar-1-21', '都；有的 / 有些', '都 nói điều đúng cho toàn nhóm; 有的 và 有些 chỉ một phần trong nhóm.'),
        ('H1-13', 'hsk3-grammar-1-22', '非常、很、太、真、有（一）点儿', 'Các phó từ đặt trước tính từ để điều chỉnh mức độ. 有点儿 thường đi với điều người nói thấy không như ý.'),
        ('H1-13', 'hsk3-grammar-1-23', '形容词谓语句；感叹句', 'Tính từ hoặc cụm tính từ có thể trực tiếp làm vị ngữ. 太…了 hoặc 真… tạo lời cảm thán.'),
        ('H1-14', 'hsk3-grammar-1-24', '什么、谁、怎么、怎么样', 'Dùng để hỏi sự vật, người, cách thực hiện hoặc tình trạng. Đặt từ hỏi vào đúng vị trí của thông tin cần trả lời.'),
        ('H1-14', 'hsk3-grammar-1-25', '是非问句；特指问句；正反问句', 'Có thể hỏi bằng 吗, bằng từ để hỏi hoặc bằng dạng khẳng định–phủ định như 去不去.'),
        ('H1-15', 'hsk3-grammar-1-26', '和 / 对 + 对象；喂', '和 đưa vào người cùng tham gia, 对 hướng lời nói hoặc thái độ đến đối tượng. 喂 dùng để mở đầu cuộc gọi hoặc gọi sự chú ý.'),
        ('H1-15', 'hsk3-grammar-1-27', '主语 + V + 人 + 物', 'Câu hai tân ngữ đặt người nhận trước vật nhận, ví dụ 我给你一本书.'),
        ('H1-16', 'hsk3-grammar-1-28', '祈使句；吧；呢', 'Câu cầu khiến dùng để yêu cầu hoặc đề nghị. 吧 làm lời rủ nhẹ hơn; 呢 có thể chuyển câu hỏi sang người khác hoặc hỏi về thứ chưa thấy.'),
        ('H1-16', 'hsk3-grammar-1-29', '名词、代词、名词性短语作主语或宾语', 'Danh từ, đại từ và cụm danh từ có thể chỉ người hoặc vật thực hiện hay chịu tác động của hành động.'),
        ('H1-17', 'hsk3-grammar-1-30', '处所 + 是 / 有 + 名词短语', '是 xác định thứ ở một nơi; 有 giới thiệu thứ hiện diện tại nơi đó.'),
        ('H1-17', 'hsk3-grammar-1-31', '介宾短语；方位短语', 'Cụm có giới từ nêu quan hệ như 在桌上; cụm phương vị xác định vị trí như 学校前.'),
        ('H1-18', 'hsk3-grammar-1-32', '偏正短语；定语 + 名词', 'Đặt phần bổ nghĩa trước danh từ. Có thể dùng danh từ, cụm tính từ hoặc cụm số lượng; 的 thể hiện quan hệ bổ nghĩa trong những trường hợp cần thiết.'),
        ('H1-18', 'hsk3-grammar-1-33', '名词、代词作谓语；非主谓句', 'Trong ngữ cảnh phù hợp danh từ hoặc đại từ có thể làm vị ngữ. Lời chào hoặc thông báo ngắn có thể đứng độc lập không cần đủ chủ–vị.'),
        ('H1-19', 'hsk3-grammar-1-34', '副词 / 形容词作状语；陈述句', 'Trạng ngữ đứng trước vị ngữ để nêu cách thức, thời gian hoặc nơi chốn. Câu trần thuật dùng để nêu thông tin.'),
        ('H1-20', 'hsk3-grammar-1-35', '哪、哪些、哪儿、哪里', '哪 hỏi chọn mục nào; 哪些 hỏi những mục nào; 哪儿 và 哪里 hỏi vị trí.'),
        ('H1-21', 'hsk3-grammar-1-36', '连动句：动作 + 目的', 'Chủ thể thực hiện hành động thứ nhất để làm hành động thứ hai, ví dụ 我去商店买水.'),
        ('H2-01', 'hsk3-grammar-2-01', '动词重叠：AA / A一A / A了A / ABAB', 'Lặp động từ để nói làm thử hoặc làm trong chốc lát, như 看看、看一看、看了看、休息休息.'),
        ('H2-01', 'hsk3-grammar-2-02', '帮忙、游泳、跳舞、跑步', 'Các từ chỉ hoạt động này có thể tách để thêm thành phần, như 游了一次泳.'),
        ('H2-01', 'hsk3-grammar-2-03', '自己；为什么', '自己 quy chiếu về chính người đang được nói tới; 为什么 hỏi nguyên nhân.'),
        ('H2-02', 'hsk3-grammar-2-04', '从 + 时间 / 处所；往 / 从 + 方向', '从 nêu mốc bắt đầu hoặc đường đi qua; 往 chỉ hướng di chuyển.'),
        ('H2-02', 'hsk3-grammar-2-05', '动词 + 来 / 去；上、下、进、出、过、回', 'Bổ ngữ xu hướng đơn mô tả hướng của chuyển động. 来 hướng về điểm nói, 去 hướng ra xa.'),
        ('H2-02', 'hsk3-grammar-2-06', '出来 / 出去、过来 / 过去、回来 / 回去、进来 / 进去、起来、上来 / 上去、下来 / 下去', 'Bổ ngữ xu hướng kép kết hợp đường di chuyển với điểm nhìn. Ví dụ 把箱子搬进来 dùng khi đưa vật vào phía người nói.'),
        ('H2-03', 'hsk3-grammar-2-07', '可能；还、已经、有时（候）、正', '可能 nêu khả năng. Các phó từ thời gian lần lượt diễn tả còn tiếp diễn, đã xảy ra, đôi lúc hoặc đang đúng lúc.'),
        ('H2-03', 'hsk3-grammar-2-08', 'V + 过', 'Đánh dấu kinh nghiệm đã có. Phủ định thường dùng 没（有）+ động từ + 过.'),
        ('H2-03', 'hsk3-grammar-2-09', '数词 + 量词（序数）', 'Số đứng cạnh từ chỉ thứ tự theo ngữ cảnh, ví dụ 二号 cửa số hai.'),
        ('H2-04', 'hsk3-grammar-2-10', '别 + V；一……就……', '别 dùng để ngăn một việc; 一…就… nêu hai việc nối nhau ngay hoặc một việc luôn xảy ra khi có điều kiện kia.'),
        ('H2-04', 'hsk3-grammar-2-11', 'V + 错 / 懂 / 好 / 会 / 完', 'Kết quả của hành động đứng sau động từ, như 写错、听懂、做好、学会、看完.'),
        ('H2-04', 'hsk3-grammar-2-12', '动词性短语 / 主谓短语 + 的 + 名词', 'Cụm động từ hoặc chủ–vị có thể bổ nghĩa cho danh từ, như 老师推荐的书.'),
        ('H2-05', 'hsk3-grammar-2-13', '形容词重叠：AA / AABB', 'Lặp tính từ để làm miêu tả sinh động, như 红红的 hoặc 干干净净.'),
        ('H2-05', 'hsk3-grammar-2-14', 'A 比 B + 形容词（+ 数量 / 程度）；A 有 / 没有 B 那么…', 'So sánh đặc điểm và có thể chỉ độ chênh. Dùng 没有…那么… khi A không bằng B.'),
        ('H2-05', 'hsk3-grammar-2-15', 'A 比 B + V 得 + 形容词；A + V 得比 B + 形容词', 'Hai cách so sánh mức độ thực hiện cùng một hành động.'),
        ('H2-06', 'hsk3-grammar-2-16', '条、位、间、名、包；次', 'Các lượng từ dùng với vật dài, người, phòng, gói hoặc số lần. Ví dụ 一位老师、两包茶、三次.'),
        ('H2-06', 'hsk3-grammar-2-17', '多、好、最；那么、那样、这么、这样、每', '多、好 và 最 biểu thị mức độ; các từ chỉ định nêu cách thức hoặc mức độ đã biết; 每 phân phối cho từng đối tượng.'),
        ('H2-06', 'hsk3-grammar-2-18', '还是……吧；什么的', 'Mẫu đầu nêu đề nghị sau khi cân nhắc; 什么的 biểu thị còn các ví dụ cùng loại.'),
        ('H2-07', 'hsk3-grammar-2-19', '要 / 快要 / 就要……了；都……了', 'Ba cách nêu việc sắp xảy ra; 都…了 nhấn mạnh đã đến một mốc hoặc mức độ đáng chú ý.'),
        ('H2-07', 'hsk3-grammar-2-20', '万、好多、多；几 / 数词 + 多 + 量词 / 数词 + 量词 + 多', 'Diễn đạt số lớn và số ước lượng, như 十多个人 và 三个多小时.'),
        ('H2-08', 'hsk3-grammar-2-21', '左、右；—面；处所 + V 着 + 名词', '左、右 chỉ hai phía; 面 tạo từ như 左面; câu với 着 giới thiệu vật đang hiện diện trong một tư thế hoặc trạng thái.'),
        ('H2-09', 'hsk3-grammar-2-22', 'V + 得 + 形容词性短语；V + 时长；形容词 + 数量', '得 nối hành động với nhận xét về cách làm. Cụm số lượng cũng có thể nêu thời lượng hoặc mức chênh.'),
        ('H2-09', 'hsk3-grammar-2-23', '动补短语；名词性 / 动词性 / 形容词性短语', 'Nhận diện trung tâm của cụm và vai trò của nó. Trong cụm động–bổ, phần đứng sau động từ nêu kết quả, hướng hoặc trạng thái.'),
        ('H2-10', 'hsk3-grammar-2-24', '虽然…但是…；但、那', 'Nối hai vế trái dự đoán bằng 虽然…但是…; 但 diễn đạt chuyển ý; 那 dẫn kết luận hoặc bước tiếp theo.'),
        ('H2-10', 'hsk3-grammar-2-25', '连谓短语；兼语短语；请 / 叫 / 让 + 人 + V', 'Cụm liên động có nhiều động tác cùng chủ thể; với 请、叫 hoặc 让, người đứng giữa là đối tượng của động từ trước và chủ thể của động từ sau.'),
        ('H2-11', 'hsk3-grammar-2-26', '一起；常 / 经常；再、就、还是、都', '一起 nêu cùng làm; 常 và 经常 nêu tần suất. 再 có thể nêu bước sau, 就 nêu việc đến sớm hoặc là hệ quả; 还是 và 都 còn dùng để thể hiện thái độ.'),
        ('H2-11', 'hsk3-grammar-2-27', '地；得；“的”字短语', '地 nối cách thức với động từ; 得 nối động từ với bổ ngữ; cụm có 的 có thể thay cho danh từ đã rõ, như 红色的.'),
        ('H2-11', 'hsk3-grammar-2-28', 'V + 着；啊、呢、吧、的', '着 chỉ hoạt động hoặc trạng thái đang duy trì. Trợ từ cuối câu thể hiện cảm xúc, nhấn mạnh, hỏi tiếp hoặc gợi ý tùy ngữ cảnh.'),
        ('H2-12', 'hsk3-grammar-2-29', '给、比、跟、因为；跟连接词语', '给 đưa vào người nhận, 比 đưa vào đối tượng so sánh, 跟 đưa vào người cùng tham gia, 因为 dẫn nguyên nhân. 跟 cũng nối hai cụm ngang hàng.'),
        ('H2-12', 'hsk3-grammar-2-30', '受事主语；主谓谓语句；名词性短语作谓语', 'Đối tượng chịu tác động có thể làm chủ ngữ. Một cụm chủ–vị hoặc cụm danh từ cũng có thể làm vị ngữ khi ngữ cảnh phù hợp.'),
        ('H2-12', 'hsk3-grammar-2-31', '是字句（特征）；有字句（达到）；是……的', '是 có thể nêu đặc điểm; 有 nêu mức đạt tới. 是…的 nhấn mạnh thời gian, nơi chốn, cách thức hoặc người thực hiện việc đã xảy ra.'),
        ('H2-12', 'hsk3-grammar-2-32', 'V + 给 + 人 + 物；（是）A 还是 B', '给 nối động từ với người nhận và vật nhận. 还是 nối các phương án trong câu hỏi lựa chọn hoặc trong hai vế.'),
        ('H2-12', 'hsk3-grammar-2-33', '因为……所以……；因为引出原因', '因为 có thể dẫn một cụm nêu nguyên nhân hoặc nối một vế nguyên nhân với vế kết quả chứa 所以.'),
        ('H3-01', 'hsk3-grammar-3-01', '老—；—家、—子、—员', '老 trước họ có thể là cách gọi quen. 家 và 员 tạo từ chỉ người theo nghề hoặc vai trò; 子 thường tạo danh từ.'),
        ('H3-01', 'hsk3-grammar-3-02', '把 + 宾语 + V + 在 / 到 / 给 / 补语', 'Đưa vật chịu tác động lên trước động từ rồi nêu nơi đặt, người nhận hoặc kết quả, như 把书放在桌上.'),
        ('H3-02', 'hsk3-grammar-3-03', '需要、该、应该、愿意、得（děi）；不必、不用', 'Nêu nhu cầu, điều nên làm, sự sẵn lòng hoặc điều bắt buộc. 不必 và 不用 nói rằng không cần làm.'),
        ('H3-02', 'hsk3-grammar-3-04', '规定：必须 + V；根据 + 依据', '必须 chỉ điều bắt buộc; 根据 dẫn căn cứ cho nhận định hoặc cách xử lý.'),
        ('H3-03', 'hsk3-grammar-3-05', '如果……就……；……的话，就……', 'Đưa điều kiện lên vế trước và hệ quả lên vế sau. 的话 có thể đứng ở cuối vế điều kiện.'),
        ('H3-03', 'hsk3-grammar-3-06', '马上、先、一会儿、刚、刚刚、一直、才', 'Các phó từ phân biệt việc sắp làm ngay, làm trước, chờ một lúc, vừa xảy ra, kéo dài hoặc xảy ra muộn.'),
        ('H3-04', 'hsk3-grammar-3-07', '先……，再 / 然后……；……了……就……', 'Nối các bước theo thứ tự. Mẫu có 了 và 就 nêu làm việc sau ngay khi việc trước hoàn tất.'),
        ('H3-04', 'hsk3-grammar-3-08', '向、为、关于；对……来说', '向 và 为 có thể nêu người hướng đến hoặc người được hưởng lợi; 关于 mở chủ đề; 对…来说 đặt góc nhìn.'),
        ('H3-04', 'hsk3-grammar-3-09', '多项定语；同位短语', 'Nhiều định ngữ cùng bổ nghĩa một danh từ. Hai thành phần đồng vị cùng chỉ một đối tượng, như 首都北京.'),
        ('H3-05', 'hsk3-grammar-3-10', '比较、还、更、特别、挺、有些、越、极', 'Các phó từ nêu mức độ tương đối, cao hoặc tăng thêm. Học vị trí trong các mẫu 挺好的, 越学越快 và 好极了.'),
        ('H3-05', 'hsk3-grammar-3-11', '越来越……；越……越……', '越来越 nêu một đặc điểm thay đổi theo thời gian; 越…越… nối hai mức biến đổi có liên hệ.'),
        ('H3-05', 'hsk3-grammar-3-12', 'V + 到 / 住 / 走 / 上；V + 出 / 起 / 下', 'Nhóm đầu nêu kết quả như 找到, 记住. Nhóm sau có thể biểu thị kết quả theo nghĩa mở rộng, như 看出 và 写下.'),
        ('H3-05', 'hsk3-grammar-3-13', 'V + 得 / 不 + V 或形容词', 'Bổ ngữ khả năng nói có đạt kết quả hay không, như 听得懂 / 听不懂.'),
        ('H3-06', 'hsk3-grammar-3-14', '一边……一边……；一会儿……一会儿……', 'Mẫu đầu nêu hai việc cùng diễn ra; mẫu sau nêu hai hành động hoặc trạng thái luân phiên.'),
        ('H3-06', 'hsk3-grammar-3-15', 'V₁ 着 + V₂；V + 上 / 起来 / 下去 / 下来', '着 nêu động tác kèm theo. 上 và 起来 có thể chỉ bắt đầu; 下去 chỉ tiếp diễn và 下来 có thể nêu sự duy trì đến một mốc.'),
        ('H3-06', 'hsk3-grammar-3-16', '处所词 + V + 补语（+ 了）+ 数量短语 + 人 / 物', 'Câu tồn hiện giới thiệu người/vật xuất hiện hoặc biến mất tại một nơi, như 门口走进来两个人.'),
        ('H3-07', 'hsk3-grammar-3-17', '总、总是、又、常常；又……又……', 'Nhóm đầu nêu tần suất hoặc sự lặp lại. 又…又… nối hai đặc điểm hoặc hành động cùng đúng.'),
        ('H3-07', 'hsk3-grammar-3-18', '形容词 + 得很；形容词 / V + 极了 / 坏了', 'Các bổ ngữ này nhấn mạnh mức độ, như 冷得很, 高兴极了 hoặc 累坏了.'),
        ('H3-07', 'hsk3-grammar-3-19', '动词 + 时间段 + 了（结束后间隔）', 'Dùng khoảng thời gian để nói đã bao lâu kể từ lúc một việc kết thúc, như 他离开三天了.'),
        ('H3-08', 'hsk3-grammar-3-20', '除了……（以外），……还 / 也 / 都……', '还 hoặc 也 bổ sung đối tượng ngoài mục đã nêu; 都 có thể nói phần còn lại đều có chung đặc điểm.'),
        ('H3-08', 'hsk3-grammar-3-21', '把、双、张、种、层、封、页、辆、节、所、班、段、头、句；碗、盘', 'Chọn lượng từ phù hợp như 一封信, 一节课, 一辆车 hoặc 一碗饭. 公斤、斤、角、毛、刻、米 dùng cho đơn vị đo.'),
        ('H3-08', 'hsk3-grammar-3-22', '口、回、遍、声；个个、张张；一盘一盘', 'Nhóm đầu đếm lần hoặc đơn vị của hành động. Lặp lượng từ để nêu từng đơn vị; lặp cụm số–lượng để nêu lần lượt hoặc theo nhóm.'),
        ('H3-09', 'hsk3-grammar-3-23', '一……也 / 都 + 不 / 没……；一点儿也不', 'Dùng lượng nhỏ nhất với phủ định để nhấn mạnh không có ngoại lệ hoặc hoàn toàn không.'),
        ('H3-09', 'hsk3-grammar-3-24', '就、一块儿、一共、只、到处、只是', 'Các phó từ giới hạn phạm vi, nêu cùng làm, tổng số hoặc phân bố khắp nơi. 就 và 只是 có thể thu hẹp điều được nói.'),
        ('H3-09', 'hsk3-grammar-3-25', '主语 + V + 宾语 + V + 补语', 'Lặp lại động từ để vừa giữ tân ngữ vừa thêm bổ ngữ, ví dụ 他跑步跑得很快.'),
        ('H3-10', 'hsk3-grammar-3-26', '（在）……以前 / 以后 / 前 / 后；从……起', 'Đặt một mốc trước hoặc sau sự việc; 从…起 nêu thời điểm bắt đầu kể từ đó.'),
        ('H3-10', 'hsk3-grammar-3-27', '东、南、西、北及各方向 + 方；中间', 'Dùng các phương hướng và 中间 để định vị, như 城东、北方 và 两栋楼中间.'),
        ('H3-10', 'hsk3-grammar-3-28', '别的、其他；或、或者', '别的 và 其他 chỉ phương án hoặc mục khác. 或 hoặc 或者 nối lựa chọn; lặp 或者 để trình bày nhiều khả năng ở cấp câu.'),
        ('H3-11', 'hsk3-grammar-3-29', '不但……而且……；虽然……可是……', 'Mẫu đầu thêm một ý mạnh hơn hoặc một ưu điểm nữa. Mẫu sau nêu kết quả trái với điều dễ dự đoán.'),
        ('H3-11', 'hsk3-grammar-3-30', '看起来、看上去、看来、在……看来', 'Hai mẫu đầu mô tả ấn tượng qua quan sát. 看来 nêu suy đoán và 在…看来 chỉ góc nhìn của ai.'),
        ('H3-12', 'hsk3-grammar-3-31', 'A 比 B 更 / 还……；A 跟 B 一样（+ 形容词）；A 不比 B……', 'Dùng 更 hoặc 还 để nhấn chênh lệch, 一样 để nói tương đương, 不比 để phủ định việc A hơn B.'),
        ('H3-12', 'hsk3-grammar-3-32', 'A 比 B + 多 / 少 / 早 / 晚 + V + 数量', 'So sánh số lượng hoặc thời điểm của hành động, như 我比他早到十分钟.'),
        ('H3-12', 'hsk3-grammar-3-33', '为了……，……；为 + 原因 / 目的', 'Nêu việc muốn đạt được bằng hành động theo sau; 为 cũng có thể chỉ lý do hoặc mục tiêu.'),
        ('H3-13', 'hsk3-grammar-3-34', '一般来说；在……上 / 下 / 中', '一般来说 mở nhận định khái quát; 在…上、下、中 nêu phạm vi, hoàn cảnh hoặc quá trình.'),
        ('H3-13', 'hsk3-grammar-3-35', '动词性 / 形容词性短语、主谓短语作主语', 'Hoạt động, tính chất hoặc một mệnh đề có thể làm chủ đề được nhận xét, như 每天练习很重要.'),
        ('H3-14', 'hsk3-grammar-3-36', '别人、咱们；怎样 + V', '别人 chỉ người khác, 咱们 thường bao gồm cả người nghe. 怎样 + động từ dùng để hỏi cách làm.'),
        ('H3-14', 'hsk3-grammar-3-37', '疑问代词 + 都……；疑问代词 + 疑问代词；疑问代词的不定指', 'Từ để hỏi có thể chỉ bất kỳ, chỉ cùng đối tượng ở hai vế, hoặc chỉ một đối tượng chưa xác định như 什么.'),
        ('H3-14', 'hsk3-grammar-3-38', 'V 什么（啊）；不是……吗？', 'Từ hỏi có thể dùng để phản đối hoặc trách nhẹ. 不是…吗 dùng để nhắc lại điều người nói coi là đã rõ.'),
        ('H3-15', 'hsk3-grammar-3-39', '用“大概”或相邻数词表示概数', '大概 đặt trước số ước lượng; đặt hai số liền nhau như 三四个人 để nói khoảng ba hoặc bốn người.'),
        ('H3-15', 'hsk3-grammar-3-40', '大概、必须、差不多、一定、好像、几乎', 'Nêu phỏng đoán, độ chắc chắn, điều phải làm hoặc mức gần đạt.'),
        ('H3-16', 'hsk3-grammar-3-41', '只有……才……；只要……就……', '只有…才… nêu điều kiện cần; 只要…就… nêu điều kiện đủ.'),
        ('H3-16', 'hsk3-grammar-3-42', '放假、见面、结婚、洗澡；离开、完成、分开', 'Nhận diện các tổ hợp động–tân và động–bổ. Một số từ động–tân cho phép chèn lượng từ, như 见了一次面.'),
        ('H3-17', 'hsk3-grammar-3-43', '不一会儿；该……了；才、就', '不一会儿 chỉ một lúc ngắn; 该…了 báo đã đến lúc. 才 và 就 thể hiện đánh giá về mốc sớm, muộn hoặc hệ quả.'),
        ('H3-17', 'hsk3-grammar-3-44', '不 A 不 B；可、可是', 'Mẫu bốn chữ phủ định hai đặc điểm cùng lúc, như 不冷不热. 可 và 可是 có thể chuyển ý sang một điều trái dự đoán.'),
        ('H3-18', 'hsk3-grammar-3-45', '当然、其实、终于；是……的（态度）', 'Các phó từ nêu sự hiển nhiên, điều thực tế hoặc kết quả sau chờ đợi. 是…的 cũng có thể khẳng định thái độ, như 我是同意的.'),
        ('H3-19', 'hsk3-grammar-3-46', '不怎么样；看上去 + 性质', '不怎么样 là đánh giá mức thấp hoặc bình thường. 看上去 giới thiệu nhận xét dựa trên vẻ ngoài.'),
        ('H3-20', 'hsk3-grammar-3-47', '主语 + 被（+ 施事）+ V + 其他成分', 'Câu bị động đặt đối tượng chịu tác động làm chủ ngữ. Có thể nói rõ tác nhân hoặc lược bỏ khi không cần biết.')
)
INSERT INTO knowledge_item (external_id, kind, grammar_pattern, meaning_vi, metadata)
SELECT item_key, 'GRAMMAR', pattern, meaning,
    jsonb_build_object('curriculum', 'HSK 3.0 syllabus 2025-11', 'lessonKey', lesson_key)
FROM syllabus;

-- CMS prefixes logical lesson IDs with the batch UUID. Preserve the links in
-- the active edition and attach the same curriculum when a replacement is imported.
CREATE FUNCTION attach_hsk_syllabus_grammar() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO lesson_item (lesson_id, item_id)
    SELECT NEW.id, item.id
    FROM knowledge_item item
    WHERE item.external_id LIKE 'hsk3-grammar-%'
      AND item.metadata ->> 'lessonKey' = split_part(NEW.external_id, ':', -1)
    ON CONFLICT DO NOTHING;
    RETURN NEW;
END;
$$;

CREATE TRIGGER attach_hsk_syllabus_grammar
AFTER INSERT ON lesson
FOR EACH ROW
WHEN (NEW.cms_batch_id IS NOT NULL)
EXECUTE FUNCTION attach_hsk_syllabus_grammar();

INSERT INTO lesson_item (lesson_id, item_id)
SELECT lesson.id, item.id
FROM lesson
JOIN knowledge_item item ON item.metadata ->> 'lessonKey' = split_part(lesson.external_id, ':', -1)
WHERE lesson.cms_batch_id IS NOT NULL AND item.external_id LIKE 'hsk3-grammar-%'
ON CONFLICT DO NOTHING;
