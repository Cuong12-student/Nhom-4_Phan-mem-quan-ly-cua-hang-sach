package qlchs.service;

import qlchs.model.Book;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Nguồn tóm tắt offline cho E-Library.
 *
 * <p>Không gọi mạng và không thay đổi cấu trúc database, vì vậy popup chi tiết
 * sách luôn mở nhanh và không làm ảnh hưởng dữ liệu sách hiện có.</p>
 */
public final class BookSummaryService {

    private final Map<String, String> summaries = new LinkedHashMap<>();

    public BookSummaryService() {
        summaries.put("audio dac nhan tam",
                "Phiên bản audio dẫn người nghe qua những nguyên tắc giao tiếp nền tảng: "
                + "biết lắng nghe, tôn trọng người đối diện và tạo ảnh hưởng bằng sự chân thành. "
                + "Các tình huống gần gũi giúp người nghe nhận ra cách góp ý, thuyết phục và xử lý "
                + "mâu thuẫn khéo léo hơn. Giá trị chính của cuốn sách không nằm ở mẹo thao túng, "
                + "mà ở việc xây dựng những mối quan hệ bền vững từ sự thấu hiểu.");

        summaries.put("dac nhan tam",
                "Cuốn sách tập trung vào nghệ thuật giao tiếp và cách xây dựng quan hệ bằng sự chân thành. "
                + "Từ việc biết lắng nghe, ghi nhận người khác đến cách góp ý mà không làm tổn thương, "
                + "mỗi nguyên tắc đều hướng người đọc tới sự tôn trọng và thấu hiểu. "
                + "Đây không phải công thức để thao túng, mà là lời nhắc rằng sức ảnh hưởng lâu dài "
                + "được tạo nên từ cách ta đối xử với con người.");

        summaries.put("nha gia kim",
                "Santiago, một chàng chăn cừu trẻ, rời bỏ cuộc sống quen thuộc để đi tìm kho báu trong giấc mơ. "
                + "Trên hành trình băng qua sa mạc, cậu học cách lắng nghe trái tim, đọc những dấu hiệu "
                + "và kiên trì với điều mình thật sự khao khát. Câu chuyện giản dị nhưng giàu tính biểu tượng "
                + "về ước mơ, lòng can đảm và việc đôi khi kho báu quý nhất chính là con người ta trở thành sau chuyến đi.");

        summaries.put("dune xu cat",
                "Gia tộc Atreides được giao cai quản Arrakis, hành tinh sa mạc duy nhất sản sinh ra hương dược quý giá. "
                + "Paul Atreides nhanh chóng bị cuốn vào âm mưu chính trị, chiến tranh quyền lực và lời tiên tri của cư dân Fremen. "
                + "Qua một thế giới khoa học viễn tưởng rộng lớn, tác phẩm đặt ra những câu hỏi về sinh thái, tôn giáo, "
                + "quyền lực và cái giá của một vị cứu tinh.");

        summaries.put("sapiens luoc su",
                "Cuốn sách kể lại hành trình của loài người từ một sinh vật bình thường đến lực lượng có khả năng định hình cả hành tinh. "
                + "Tác giả lần theo các cuộc cách mạng nhận thức, nông nghiệp và khoa học để giải thích cách ngôn ngữ, "
                + "niềm tin chung, tiền tệ và thể chế giúp con người hợp tác trên quy mô lớn. "
                + "Tác phẩm mở ra nhiều góc nhìn để người đọc tự hỏi tiến bộ đã đem lại điều gì và hạnh phúc có thực sự tăng lên hay không.");

        summaries.put("harry potter",
                "Harry lớn lên trong một gia đình không yêu thương rồi bất ngờ biết mình là phù thủy. "
                + "Tại Hogwarts, cậu tìm thấy tình bạn, khám phá thế giới phép thuật và dần đối diện với bí mật đen tối gắn với quá khứ của mình. "
                + "Bên dưới những cuộc phiêu lưu kỳ ảo là câu chuyện về lòng dũng cảm, lựa chọn, tình bạn "
                + "và sức mạnh của tình yêu trước nỗi sợ hãi.");

        summaries.put("cha giau cha ngheo",
                "Tác phẩm đối chiếu hai cách nhìn về tiền bạc để nhấn mạnh vai trò của kiến thức tài chính. "
                + "Người đọc được gợi ý phân biệt tài sản với tiêu sản, quan tâm đến dòng tiền và chủ động học cách quản lý rủi ro. "
                + "Cuốn sách khuyến khích tư duy dài hạn và tinh thần tự chịu trách nhiệm, "
                + "nhưng các ví dụ nên được xem như góc nhìn tham khảo chứ không phải công thức làm giàu chắc chắn.");

        summaries.put("toi ac va hinh phat",
                "Raskolnikov, một sinh viên nghèo ở Saint Petersburg, gây ra tội ác vì tin rằng mình có thể đứng trên chuẩn mực đạo đức thông thường. "
                + "Sau đó, sự day dứt và nỗi sợ bị phát hiện bào mòn tinh thần anh từng ngày. "
                + "Cuốn tiểu thuyết đi sâu vào tội lỗi, lương tri, nghèo đói và khả năng cứu rỗi, "
                + "đồng thời đặt người đọc trước câu hỏi liệu một lý tưởng có thể biện minh cho việc làm tổn thương con người hay không.");

        summaries.put("mat ma da vinci",
                "Một vụ án tại bảo tàng Louvre kéo chuyên gia biểu tượng Robert Langdon và Sophie Neveu vào chuỗi mật mã được giấu trong nghệ thuật và lịch sử. "
                + "Khi lần theo từng manh mối, họ vừa chạy trốn sự truy đuổi vừa tiếp cận một bí mật có thể làm đảo lộn nhiều niềm tin lâu đời. "
                + "Nhịp truyện nhanh, nhiều câu đố và những cú đổi hướng tạo nên một hành trình trinh thám giàu không khí bí ẩn.");

        summaries.put("nha dau tu thong minh",
                "Cuốn sách trình bày nền tảng của đầu tư giá trị: mua với biên an toàn, phân biệt đầu tư với đầu cơ "
                + "và không để cảm xúc của thị trường điều khiển quyết định. Hình tượng “Ngài Thị Trường” cho thấy giá cả có thể thất thường "
                + "trong khi giá trị doanh nghiệp cần được đánh giá bằng kỷ luật và dữ liệu. "
                + "Thông điệp cốt lõi là bảo vệ vốn, kiên nhẫn và tránh ảo tưởng làm giàu nhanh.");

        summaries.put("luoc su thoi gian",
                "Stephen Hawking đưa người đọc bước vào những câu hỏi lớn của vũ trụ: nguồn gốc thời gian, Big Bang, hố đen "
                + "và mối quan hệ giữa thuyết tương đối với cơ học lượng tử. Những khái niệm phức tạp được diễn giải bằng hình ảnh và suy luận gần gũi, "
                + "giúp người đọc hình dung cách khoa học tìm kiếm một mô tả thống nhất cho vũ trụ. "
                + "Cuốn sách cũng truyền tải vẻ đẹp của sự tò mò trước những điều con người chưa biết.");

        summaries.put("tam ly hoc toi pham",
                "Cuốn sách tiếp cận hành vi phạm tội qua động cơ, hoàn cảnh, dấu hiệu tâm lý và quá trình điều tra. "
                + "Người đọc được dẫn qua cách chuyên gia quan sát lời khai, mô thức hành vi và những yếu tố có thể tác động đến quyết định của một cá nhân. "
                + "Tác phẩm nhấn mạnh rằng phân tích tâm lý cần dựa trên chứng cứ và bối cảnh, "
                + "không nên biến một đặc điểm đơn lẻ thành kết luận chắc chắn về con người.");
    }

    public String getSummary(Book book) {
        if (book == null) {
            return defaultSummary("cuốn sách này", "tác giả");
        }

        String normalizedTitle = normalize(book.getBookName());
        for (Map.Entry<String, String> entry : summaries.entrySet()) {
            if (normalizedTitle.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return defaultSummary(safe(book.getBookName(), "Cuốn sách này"),
                safe(book.getAuthor(), "tác giả"));
    }

    private String defaultSummary(String title, String author) {
        return title + " của " + author + " mở ra một hành trình đọc giàu cảm xúc và nhiều điều để suy ngẫm. "
                + "Nội dung dẫn dắt người đọc khám phá các nhân vật, ý tưởng và lựa chọn quan trọng của tác phẩm. "
                + "Bản tóm tắt chi tiết đang được Creative Book tiếp tục biên soạn; bạn vẫn có thể thuê hoặc sở hữu sách "
                + "để trải nghiệm trọn vẹn câu chuyện.";
    }

    private String normalize(String value) {
        String text = safe(value, "").toLowerCase(Locale.ROOT);
        text = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return text.replace('đ', 'd')
                .replaceAll("[^a-z0-9]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
}
