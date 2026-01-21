package CRT.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import CRT.entity.Progress;
import CRT.entity.User;

public interface ProgressRepository extends JpaRepository<Progress, Long> {
    List<Progress> findByUser(User user);
    
    Optional<Progress> findByUserAndLessonId(User user, String lessonId);
    
    Optional<Progress> findByUserAndModule(User user, String module);
    
    void deleteByUserAndLessonId(User user, String lessonId);
}
