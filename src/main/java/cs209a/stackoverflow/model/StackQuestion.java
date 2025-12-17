package cs209a.stackoverflow.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;
import java.time.Instant;
import java.util.List;

@Data
@Entity
@Table(name = "questions")
public class StackQuestion {

    @Id
    private Long questionId; // 对应 JSON: question_id

    @Column(columnDefinition = "TEXT")
    private String title;

    @Column(columnDefinition = "TEXT") // 必须存储正文用于分析
    private String body;

    private boolean isAnswered;
    private int answerCount;
    private int viewCount;
    private int score;

    private Long creationDate; // 对应 JSON: creation_date (秒级时间戳)
    private Long closedDate;   // 对应 JSON: closed_date
    private String closedReason;

    private String link;

    // 存储 Tags，使用 @ElementCollection 自动生成关联表
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "question_tags", joinColumns = @JoinColumn(name = "question_id"))
    @Column(name = "tag")
    private List<String> tags;

    // 关联：一个问题有多个回答
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @ToString.Exclude
    private List<StackAnswer> answers;

    // 关联：一个问题有多个评论
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @ToString.Exclude
    private List<StackComment> comments;
}