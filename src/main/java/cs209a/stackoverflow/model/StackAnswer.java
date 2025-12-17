package cs209a.stackoverflow.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;

@Data
@Entity
@Table(name = "answers")
public class StackAnswer {

    @Id
    private Long answerId;

    @Column(columnDefinition = "TEXT")
    private String body;

    private int score;
    private boolean isAccepted;
    private Long creationDate;

    // 外键关联回 Question
    @ManyToOne
    @JoinColumn(name = "question_id")
    @ToString.Exclude
    private StackQuestion question;
}