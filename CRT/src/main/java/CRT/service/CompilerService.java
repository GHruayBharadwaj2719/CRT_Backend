package CRT.service;

import CRT.dto.CodeRequest;
import CRT.dto.CodeResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.*;

@Service
public class CompilerService {

    private static final long TIMEOUT_SECONDS = 10;
    private static final String TEMP_DIR = System.getProperty("java.io.tmpdir") + File.separator + "crt_compiler";
    
    // MinGW paths (MSYS2 installation)
    private static final String GCC_PATH = "C:\\msys64\\mingw64\\bin\\gcc.exe";
    private static final String GPP_PATH = "C:\\msys64\\mingw64\\bin\\g++.exe";
    private static final String MINGW_BIN = "C:\\msys64\\mingw64\\bin";
    
    // Python path
    private static final String PYTHON_PATH = "C:\\Users\\Hruda\\AppData\\Local\\Programs\\Python\\Python312\\python.exe";

    @Autowired
    private DataSource dataSource;

    public CompilerService() {
        // Create temp directory if it doesn't exist
        new File(TEMP_DIR).mkdirs();
    }

    public CodeResponse compile(CodeRequest request) {
        String language = request.getLanguage().toLowerCase();
        
        switch (language) {
            case "java":
                if (!isCommandAvailable("javac")) {
                    return new CodeResponse(null, "Java compiler (javac) is not installed or not in PATH", false, 0);
                }
                return compileAndRunJava(request.getCode(), request.getInput());
            case "python":
                String pythonCmd = getPythonCommand();
                if (pythonCmd == null) {
                    return new CodeResponse(null, "Python is not installed or not in PATH", false, 0);
                }
                return runPython(request.getCode(), request.getInput(), pythonCmd);
            case "cpp":
            case "c++":
            case "cpp17":
            case "cpp14":
            case "cpp11":
                if (!new File(GPP_PATH).exists()) {
                    return new CodeResponse(null, "C++ compiler (g++) is not installed. Please install MinGW/MSYS2.", false, 0);
                }
                return compileAndRunCpp(request.getCode(), request.getInput());
            case "c":
                if (!new File(GCC_PATH).exists()) {
                    return new CodeResponse(null, "C compiler (gcc) is not installed. Please install MinGW/MSYS2.", false, 0);
                }
                return compileAndRunC(request.getCode(), request.getInput());
            case "sql":
                return runSQL(request.getCode());
            default:
                return new CodeResponse(null, "Unsupported language: " + language, false, 0);
        }
    }

    private boolean isCommandAvailable(String command) {
        try {
            ProcessBuilder builder = new ProcessBuilder(command, "--version");
            builder.redirectErrorStream(true);
            Process process = builder.start();
            process.waitFor(5, TimeUnit.SECONDS);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String getPythonCommand() {
        // Try full path first
        if (new File(PYTHON_PATH).exists()) {
            return PYTHON_PATH;
        }
        // Try "python" in PATH, then "python3"
        if (isCommandAvailable("python")) {
            return "python";
        } else if (isCommandAvailable("python3")) {
            return "python3";
        }
        return null;
    }

    private CodeResponse compileAndRunJava(String code, String input) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String className = "Main";
        String dirPath = TEMP_DIR + File.separator + uuid;
        String filePath = dirPath + File.separator + className + ".java";

        try {
            // Create directory
            new File(dirPath).mkdirs();

            // Extract class name from code if present
            if (code.contains("public class ")) {
                int startIndex = code.indexOf("public class ") + 13;
                int endIndex = code.indexOf(" ", startIndex);
                if (endIndex == -1) endIndex = code.indexOf("{", startIndex);
                if (endIndex > startIndex) {
                    className = code.substring(startIndex, endIndex).trim();
                    filePath = dirPath + File.separator + className + ".java";
                }
            }

            // Write code to file
            Files.writeString(Path.of(filePath), code);

            // Compile
            ProcessBuilder compileBuilder = new ProcessBuilder("javac", filePath);
            compileBuilder.directory(new File(dirPath));
            Process compileProcess = compileBuilder.start();
            
            // Read both streams in separate threads to prevent blocking
            ExecutorService compileExecutor = Executors.newFixedThreadPool(2);
            Future<String> compileOutputFuture = compileExecutor.submit(() -> readStream(compileProcess.getInputStream()));
            Future<String> compileErrorFuture = compileExecutor.submit(() -> readStream(compileProcess.getErrorStream()));
            
            boolean compileFinished = compileProcess.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            
            String compileOutput = "";
            String compileError = "";
            try {
                compileOutput = compileOutputFuture.get(2, TimeUnit.SECONDS);
                compileError = compileErrorFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                // Continue with empty strings
            }
            compileExecutor.shutdown();

            if (!compileFinished) {
                compileProcess.destroyForcibly();
                cleanup(dirPath);
                return new CodeResponse(null, "Compilation timed out", false, 0);
            }

            if (compileProcess.exitValue() != 0) {
                cleanup(dirPath);
                String errorMsg = compileError.isEmpty() ? compileOutput : compileError;
                return new CodeResponse(null, errorMsg, false, 0);
            }

            // Run
            long startTime = System.currentTimeMillis();
            ProcessBuilder runBuilder = new ProcessBuilder("java", "-cp", dirPath, className);
            runBuilder.directory(new File(dirPath));
            Process runProcess = runBuilder.start();

            // Provide input and always close stdin
            if (input != null && !input.isEmpty()) {
                runProcess.getOutputStream().write(input.getBytes());
                runProcess.getOutputStream().flush();
            }
            runProcess.getOutputStream().close();

            // Read output and error in separate threads to prevent blocking
            ExecutorService executor = Executors.newFixedThreadPool(2);
            Future<String> outputFuture = executor.submit(() -> readStream(runProcess.getInputStream()));
            Future<String> errorFuture = executor.submit(() -> readStream(runProcess.getErrorStream()));

            boolean finished = runProcess.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            long executionTime = System.currentTimeMillis() - startTime;

            if (!finished) {
                runProcess.destroyForcibly();
                executor.shutdownNow();
                cleanup(dirPath);
                return new CodeResponse(null, "Execution timed out (limit: " + TIMEOUT_SECONDS + "s)", false, executionTime);
            }

            String output = "";
            String error = "";
            try {
                output = outputFuture.get(2, TimeUnit.SECONDS);
                error = errorFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                // If we can't get output, continue with empty string
            }
            executor.shutdown();

            cleanup(dirPath);

            if (runProcess.exitValue() != 0) {
                return new CodeResponse(output, error, false, executionTime);
            }

            // Provide helpful message if output is empty
            if (output == null || output.isEmpty()) {
                output = "(Program executed successfully with no output)";
            }

            return new CodeResponse(output, null, true, executionTime);

        } catch (Exception e) {
            cleanup(dirPath);
            return new CodeResponse(null, "Error: " + e.getMessage(), false, 0);
        }
    }

    private CodeResponse runPython(String code, String input, String pythonCmd) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String dirPath = TEMP_DIR + File.separator + uuid;
        String filePath = dirPath + File.separator + "main.py";

        try {
            new File(dirPath).mkdirs();
            Files.writeString(Path.of(filePath), code);

            long startTime = System.currentTimeMillis();
            ProcessBuilder builder = new ProcessBuilder(pythonCmd, "-u", filePath);
            builder.directory(new File(dirPath));
            Process process = builder.start();

            // Always close stdin after writing input
            if (input != null && !input.isEmpty()) {
                process.getOutputStream().write(input.getBytes());
                process.getOutputStream().flush();
            }
            process.getOutputStream().close();

            // Read output and error in separate threads to prevent blocking
            ExecutorService executor = Executors.newFixedThreadPool(2);
            Future<String> outputFuture = executor.submit(() -> readStream(process.getInputStream()));
            Future<String> errorFuture = executor.submit(() -> readStream(process.getErrorStream()));

            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            long executionTime = System.currentTimeMillis() - startTime;

            if (!finished) {
                process.destroyForcibly();
                executor.shutdownNow();
                cleanup(dirPath);
                return new CodeResponse(null, "Execution timed out (limit: " + TIMEOUT_SECONDS + "s)", false, executionTime);
            }

            String output = "";
            String error = "";
            try {
                output = outputFuture.get(2, TimeUnit.SECONDS);
                error = errorFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                // If we can't get output, continue with empty string
            }
            executor.shutdown();

            cleanup(dirPath);

            if (process.exitValue() != 0) {
                return new CodeResponse(output, error, false, executionTime);
            }

            // Provide helpful message if output is empty
            if (output == null || output.isEmpty()) {
                output = "(Program executed successfully with no output)";
            }

            return new CodeResponse(output, null, true, executionTime);

        } catch (Exception e) {
            cleanup(dirPath);
            return new CodeResponse(null, "Error: " + e.getMessage(), false, 0);
        }
    }

    private CodeResponse compileAndRunCpp(String code, String input) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String dirPath = TEMP_DIR + File.separator + uuid;
        String filePath = dirPath + File.separator + "main.cpp";
        String exePath = dirPath + File.separator + "main.exe";

        try {
            new File(dirPath).mkdirs();
            Files.writeString(Path.of(filePath), code);

            // Compile with g++ using static linking to avoid DLL issues
            ProcessBuilder compileBuilder = new ProcessBuilder(GPP_PATH, "-static", "-o", exePath, filePath);
            compileBuilder.directory(new File(dirPath));
            // Add MinGW bin to PATH for DLL dependencies
            compileBuilder.environment().put("PATH", MINGW_BIN + ";" + System.getenv("PATH"));
            Process compileProcess = compileBuilder.start();
            
            // Read both streams in separate threads to prevent blocking
            ExecutorService compileExecutor = Executors.newFixedThreadPool(2);
            Future<String> compileOutputFuture = compileExecutor.submit(() -> readStream(compileProcess.getInputStream()));
            Future<String> compileErrorFuture = compileExecutor.submit(() -> readStream(compileProcess.getErrorStream()));
            
            boolean compileFinished = compileProcess.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            
            String compileOutput = "";
            String compileError = "";
            try {
                compileOutput = compileOutputFuture.get(2, TimeUnit.SECONDS);
                compileError = compileErrorFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                // Continue with empty strings
            }
            compileExecutor.shutdown();

            if (!compileFinished) {
                compileProcess.destroyForcibly();
                cleanup(dirPath);
                return new CodeResponse(null, "Compilation timed out", false, 0);
            }

            if (compileProcess.exitValue() != 0) {
                cleanup(dirPath);
                String errorMsg = compileError.isEmpty() ? compileOutput : compileError;
                return new CodeResponse(null, errorMsg, false, 0);
            }

            // Run
            long startTime = System.currentTimeMillis();
            ProcessBuilder runBuilder = new ProcessBuilder(exePath);
            runBuilder.directory(new File(dirPath));
            // Add MinGW bin to PATH for runtime DLL dependencies
            runBuilder.environment().put("PATH", MINGW_BIN + ";" + System.getenv("PATH"));
            Process runProcess = runBuilder.start();

            // Provide input and always close stdin
            if (input != null && !input.isEmpty()) {
                runProcess.getOutputStream().write(input.getBytes());
                runProcess.getOutputStream().flush();
            }
            runProcess.getOutputStream().close();

            // Read output and error in separate threads to prevent blocking
            ExecutorService executor = Executors.newFixedThreadPool(2);
            Future<String> outputFuture = executor.submit(() -> readStream(runProcess.getInputStream()));
            Future<String> errorFuture = executor.submit(() -> readStream(runProcess.getErrorStream()));

            boolean finished = runProcess.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            long executionTime = System.currentTimeMillis() - startTime;

            if (!finished) {
                runProcess.destroyForcibly();
                executor.shutdownNow();
                cleanup(dirPath);
                return new CodeResponse(null, "Execution timed out (limit: " + TIMEOUT_SECONDS + "s)", false, executionTime);
            }

            String output = "";
            String error = "";
            try {
                output = outputFuture.get(2, TimeUnit.SECONDS);
                error = errorFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                // If we can't get output, continue with empty string
            }
            executor.shutdown();

            cleanup(dirPath);

            if (runProcess.exitValue() != 0) {
                return new CodeResponse(output, error, false, executionTime);
            }

            // Provide helpful message if output is empty
            if (output == null || output.isEmpty()) {
                output = "(Program executed successfully with no output)";
            }

            return new CodeResponse(output, null, true, executionTime);

        } catch (Exception e) {
            cleanup(dirPath);
            return new CodeResponse(null, "Error: " + e.getMessage(), false, 0);
        }
    }

    private CodeResponse compileAndRunC(String code, String input) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String dirPath = TEMP_DIR + File.separator + uuid;
        String filePath = dirPath + File.separator + "main.c";
        String exePath = dirPath + File.separator + "main.exe";

        try {
            new File(dirPath).mkdirs();
            Files.writeString(Path.of(filePath), code);

            // Compile with gcc using static linking to avoid DLL issues
            ProcessBuilder compileBuilder = new ProcessBuilder(GCC_PATH, "-static", "-o", exePath, filePath);
            compileBuilder.directory(new File(dirPath));
            // Add MinGW bin to PATH for DLL dependencies
            compileBuilder.environment().put("PATH", MINGW_BIN + ";" + System.getenv("PATH"));
            Process compileProcess = compileBuilder.start();
            
            // Read both streams in separate threads to prevent blocking
            ExecutorService compileExecutor = Executors.newFixedThreadPool(2);
            Future<String> compileOutputFuture = compileExecutor.submit(() -> readStream(compileProcess.getInputStream()));
            Future<String> compileErrorFuture = compileExecutor.submit(() -> readStream(compileProcess.getErrorStream()));
            
            boolean compileFinished = compileProcess.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            
            String compileOutput = "";
            String compileError = "";
            try {
                compileOutput = compileOutputFuture.get(2, TimeUnit.SECONDS);
                compileError = compileErrorFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                // Continue with empty strings
            }
            compileExecutor.shutdown();

            if (!compileFinished) {
                compileProcess.destroyForcibly();
                cleanup(dirPath);
                return new CodeResponse(null, "Compilation timed out", false, 0);
            }

            if (compileProcess.exitValue() != 0) {
                cleanup(dirPath);
                String errorMsg = compileError.isEmpty() ? compileOutput : compileError;
                return new CodeResponse(null, errorMsg, false, 0);
            }

            // Run
            long startTime = System.currentTimeMillis();
            ProcessBuilder runBuilder = new ProcessBuilder(exePath);
            runBuilder.directory(new File(dirPath));
            // Add MinGW bin to PATH for runtime DLL dependencies
            runBuilder.environment().put("PATH", MINGW_BIN + ";" + System.getenv("PATH"));
            Process runProcess = runBuilder.start();

            // Provide input and always close stdin
            if (input != null && !input.isEmpty()) {
                runProcess.getOutputStream().write(input.getBytes());
                runProcess.getOutputStream().flush();
            }
            runProcess.getOutputStream().close();

            // Read output and error in separate threads to prevent blocking
            ExecutorService executor = Executors.newFixedThreadPool(2);
            Future<String> outputFuture = executor.submit(() -> readStream(runProcess.getInputStream()));
            Future<String> errorFuture = executor.submit(() -> readStream(runProcess.getErrorStream()));

            boolean finished = runProcess.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            long executionTime = System.currentTimeMillis() - startTime;

            if (!finished) {
                runProcess.destroyForcibly();
                executor.shutdownNow();
                cleanup(dirPath);
                return new CodeResponse(null, "Execution timed out (limit: " + TIMEOUT_SECONDS + "s)", false, executionTime);
            }

            String output = "";
            String error = "";
            try {
                output = outputFuture.get(2, TimeUnit.SECONDS);
                error = errorFuture.get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                // If we can't get output, continue with empty string
            }
            executor.shutdown();

            cleanup(dirPath);

            if (runProcess.exitValue() != 0) {
                return new CodeResponse(output, error, false, executionTime);
            }

            // Provide helpful message if output is empty
            if (output == null || output.isEmpty()) {
                output = "(Program executed successfully with no output)";
            }

            return new CodeResponse(output, null, true, executionTime);

        } catch (Exception e) {
            cleanup(dirPath);
            return new CodeResponse(null, "Error: " + e.getMessage(), false, 0);
        }
    }

    private CodeResponse runSQL(String code) {
        long startTime = System.currentTimeMillis();
        String schemaName = "sandbox_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        
        try (Connection conn = dataSource.getConnection()) {
            StringBuilder output = new StringBuilder();
            
            // Create a temporary sandbox schema for isolation
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE SCHEMA " + schemaName);
                stmt.execute("SET search_path TO " + schemaName);
            }
            
            try {
                // Split SQL statements by semicolon (handling multi-statement queries)
                String[] statements = code.split(";");
                
                for (String sql : statements) {
                    sql = sql.trim();
                    if (sql.isEmpty()) continue;
                    
                    try (Statement stmt = conn.createStatement()) {
                        boolean hasResultSet = stmt.execute(sql);
                        
                        if (hasResultSet) {
                            // SELECT query - format results as a table
                            try (ResultSet rs = stmt.getResultSet()) {
                                output.append(formatResultSet(rs));
                            }
                        } else {
                            // INSERT, UPDATE, DELETE, CREATE, etc.
                            int updateCount = stmt.getUpdateCount();
                            if (updateCount >= 0) {
                                String sqlUpper = sql.toUpperCase().trim();
                                if (sqlUpper.startsWith("INSERT")) {
                                    output.append("✓ ").append(updateCount).append(" row(s) inserted.\n");
                                } else if (sqlUpper.startsWith("UPDATE")) {
                                    output.append("✓ ").append(updateCount).append(" row(s) updated.\n");
                                } else if (sqlUpper.startsWith("DELETE")) {
                                    output.append("✓ ").append(updateCount).append(" row(s) deleted.\n");
                                } else if (sqlUpper.startsWith("CREATE")) {
                                    output.append("✓ Statement executed successfully.\n");
                                } else if (sqlUpper.startsWith("DROP")) {
                                    output.append("✓ Statement executed successfully.\n");
                                } else if (sqlUpper.startsWith("ALTER")) {
                                    output.append("✓ Statement executed successfully.\n");
                                } else {
                                    output.append("✓ ").append(updateCount).append(" row(s) affected.\n");
                                }
                            }
                        }
                    } catch (SQLException e) {
                        output.append("✗ Error: ").append(e.getMessage()).append("\n");
                    }
                }
            } finally {
                // Always cleanup: drop the sandbox schema
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("DROP SCHEMA " + schemaName + " CASCADE");
                } catch (SQLException ignored) {
                    // Schema cleanup failed, but we continue
                }
            }
            
            long executionTime = System.currentTimeMillis() - startTime;
            String result = output.toString().trim();
            if (result.isEmpty()) {
                result = "(Query executed successfully with no output)";
            }
            return new CodeResponse(result, null, true, executionTime);
            
        } catch (SQLException e) {
            long executionTime = System.currentTimeMillis() - startTime;
            return new CodeResponse(null, "SQL Error: " + e.getMessage(), false, executionTime);
        }
    }

    private String formatResultSet(ResultSet rs) throws SQLException {
        StringBuilder sb = new StringBuilder();
        ResultSetMetaData meta = rs.getMetaData();
        int columnCount = meta.getColumnCount();
        
        // Calculate column widths
        int[] widths = new int[columnCount];
        String[] headers = new String[columnCount];
        
        for (int i = 1; i <= columnCount; i++) {
            headers[i - 1] = meta.getColumnLabel(i);
            widths[i - 1] = headers[i - 1].length();
        }
        
        // Collect all rows to calculate max width
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        while (rs.next()) {
            String[] row = new String[columnCount];
            for (int i = 1; i <= columnCount; i++) {
                Object value = rs.getObject(i);
                row[i - 1] = value == null ? "NULL" : value.toString();
                widths[i - 1] = Math.max(widths[i - 1], row[i - 1].length());
            }
            rows.add(row);
        }
        
        // Build separator line
        StringBuilder separator = new StringBuilder("+");
        for (int width : widths) {
            separator.append("-".repeat(width + 2)).append("+");
        }
        separator.append("\n");
        
        // Print header
        sb.append(separator);
        sb.append("|");
        for (int i = 0; i < columnCount; i++) {
            sb.append(" ").append(String.format("%-" + widths[i] + "s", headers[i])).append(" |");
        }
        sb.append("\n");
        sb.append(separator);
        
        // Print rows
        for (String[] row : rows) {
            sb.append("|");
            for (int i = 0; i < columnCount; i++) {
                sb.append(" ").append(String.format("%-" + widths[i] + "s", row[i])).append(" |");
            }
            sb.append("\n");
        }
        sb.append(separator);
        sb.append(rows.size()).append(" row(s) returned.\n");
        
        return sb.toString();
    }

    private String readStream(InputStream stream) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
        }
        return sb.toString().trim();
    }

    private void cleanup(String dirPath) {
        try {
            File dir = new File(dirPath);
            if (dir.exists()) {
                File[] files = dir.listFiles();
                if (files != null) {
                    for (File file : files) {
                        file.delete();
                    }
                }
                dir.delete();
            }
        } catch (Exception ignored) {}
    }
}
