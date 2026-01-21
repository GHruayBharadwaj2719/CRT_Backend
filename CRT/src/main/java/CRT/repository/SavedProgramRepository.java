package CRT.repository;

import CRT.entity.SavedProgram;
import CRT.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SavedProgramRepository extends JpaRepository<SavedProgram, Long> {
    
    List<SavedProgram> findByUserOrderByUpdatedAtDesc(User user);
    
    List<SavedProgram> findByUserIdOrderByUpdatedAtDesc(Long userId);
    
    List<SavedProgram> findByUserAndLanguageOrderByUpdatedAtDesc(User user, String language);
}
