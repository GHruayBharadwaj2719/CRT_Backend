package CRT.service;

import CRT.dto.SaveProgramRequest;
import CRT.dto.SavedProgramResponse;
import CRT.entity.SavedProgram;
import CRT.entity.User;
import CRT.repository.SavedProgramRepository;
import CRT.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class SavedProgramService {

    private final SavedProgramRepository savedProgramRepository;
    private final UserRepository userRepository;

    public SavedProgramService(SavedProgramRepository savedProgramRepository, UserRepository userRepository) {
        this.savedProgramRepository = savedProgramRepository;
        this.userRepository = userRepository;
    }

    public SavedProgramResponse saveProgram(SaveProgramRequest request) {
        SavedProgram program = new SavedProgram();
        program.setName(request.getName());
        program.setLanguage(request.getLanguage());
        program.setCode(request.getCode());
        program.setInput(request.getInput());

        if (request.getUserId() != null) {
            User user = userRepository.findById(request.getUserId()).orElse(null);
            program.setUser(user);
        }

        SavedProgram saved = savedProgramRepository.save(program);
        return mapToResponse(saved);
    }

    public SavedProgramResponse updateProgram(Long id, SaveProgramRequest request) {
        SavedProgram program = savedProgramRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Program not found with id: " + id));

        program.setName(request.getName());
        program.setLanguage(request.getLanguage());
        program.setCode(request.getCode());
        program.setInput(request.getInput());

        SavedProgram saved = savedProgramRepository.save(program);
        return mapToResponse(saved);
    }

    public List<SavedProgramResponse> getProgramsByUser(Long userId) {
        List<SavedProgram> programs = savedProgramRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        return programs.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public List<SavedProgramResponse> getAllPrograms() {
        List<SavedProgram> programs = savedProgramRepository.findAll();
        return programs.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public SavedProgramResponse getProgramById(Long id) {
        SavedProgram program = savedProgramRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Program not found with id: " + id));
        return mapToResponse(program);
    }

    public void deleteProgram(Long id) {
        if (!savedProgramRepository.existsById(id)) {
            throw new RuntimeException("Program not found with id: " + id);
        }
        savedProgramRepository.deleteById(id);
    }

    private SavedProgramResponse mapToResponse(SavedProgram program) {
        return new SavedProgramResponse(
                program.getId(),
                program.getName(),
                program.getLanguage(),
                program.getCode(),
                program.getInput(),
                program.getCreatedAt(),
                program.getUpdatedAt()
        );
    }
}
