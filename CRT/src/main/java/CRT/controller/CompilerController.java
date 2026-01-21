package CRT.controller;

import CRT.dto.CodeRequest;
import CRT.dto.CodeResponse;
import CRT.dto.SaveProgramRequest;
import CRT.dto.SavedProgramResponse;
import CRT.service.CompilerService;
import CRT.service.SavedProgramService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/compiler")
public class CompilerController {

    private final CompilerService compilerService;
    private final SavedProgramService savedProgramService;

    public CompilerController(CompilerService compilerService, SavedProgramService savedProgramService) {
        this.compilerService = compilerService;
        this.savedProgramService = savedProgramService;
    }

    @PostMapping("/run")
    public CodeResponse runCode(@RequestBody CodeRequest request) {
        return compilerService.compile(request);
    }

    @GetMapping("/languages")
    public String[] getSupportedLanguages() {
        return new String[]{"java", "python", "cpp", "c", "sql"};
    }

    // Save a new program
    @PostMapping("/save")
    public ResponseEntity<SavedProgramResponse> saveProgram(@RequestBody SaveProgramRequest request) {
        SavedProgramResponse response = savedProgramService.saveProgram(request);
        return ResponseEntity.ok(response);
    }

    // Update an existing program
    @PutMapping("/save/{id}")
    public ResponseEntity<SavedProgramResponse> updateProgram(@PathVariable Long id, @RequestBody SaveProgramRequest request) {
        SavedProgramResponse response = savedProgramService.updateProgram(id, request);
        return ResponseEntity.ok(response);
    }

    // Get all saved programs for a user
    @GetMapping("/programs/user/{userId}")
    public ResponseEntity<List<SavedProgramResponse>> getProgramsByUser(@PathVariable Long userId) {
        List<SavedProgramResponse> programs = savedProgramService.getProgramsByUser(userId);
        return ResponseEntity.ok(programs);
    }

    // Get all saved programs (for guests/anonymous)
    @GetMapping("/programs")
    public ResponseEntity<List<SavedProgramResponse>> getAllPrograms() {
        List<SavedProgramResponse> programs = savedProgramService.getAllPrograms();
        return ResponseEntity.ok(programs);
    }

    // Get a specific program by ID
    @GetMapping("/programs/{id}")
    public ResponseEntity<SavedProgramResponse> getProgramById(@PathVariable Long id) {
        SavedProgramResponse program = savedProgramService.getProgramById(id);
        return ResponseEntity.ok(program);
    }

    // Delete a program
    @DeleteMapping("/programs/{id}")
    public ResponseEntity<Void> deleteProgram(@PathVariable Long id) {
        savedProgramService.deleteProgram(id);
        return ResponseEntity.noContent().build();
    }
}
