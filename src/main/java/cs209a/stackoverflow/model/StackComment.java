package cs209a.stackoverflow.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;

@Data
@Entity
@Table(name = "comments")
public class StackComment {
    @Id
    private Long commentId;

    @Column(columnDefinition = "TEXT")
    private String body;

    private Long creationDate;

    @ManyToOne
    @JoinColumn(name = "question_id")
    @ToString.Exclude
    private StackQuestion question;
}