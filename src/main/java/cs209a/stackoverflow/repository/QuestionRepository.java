package cs209a.stackoverflow.repository;

import cs209a.stackoverflow.model.StackQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<StackQuestion, Long> {
}