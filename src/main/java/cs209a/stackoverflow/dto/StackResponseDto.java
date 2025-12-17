package cs209a.stackoverflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class StackResponseDto {
    private List<Item> items;
    private int backoff; // 用于处理速率限制 [cite: 22]

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Item {
        // Question Fields
        private Long question_id;
        private String title;
        private String body;
        private boolean is_answered;
        private int view_count;
        private int answer_count;
        private int score;
        private Long creation_date;
        private Long closed_date;
        private String closed_reason;
        private String link;
        private List<String> tags;

        // Nested Answers
        private List<AnswerItem> answers;

        // Nested Comments
        private List<CommentItem> comments;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AnswerItem {
        private Long answer_id;
        private String body;
        private int score;
        private boolean is_accepted;
        private Long creation_date;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CommentItem {
        private Long comment_id;
        private String body;
        private Long creation_date;
    }
}