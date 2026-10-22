package org.yuemi.git;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GitCredentialDatabaseManager implements AutoCloseable {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Connection connection;
    private final Logger logger;

    public GitCredentialDatabaseManager(File pluginFolder, String filePassword, String dbPassword) {
        this(pluginFolder, filePassword, dbPassword, Logger.getLogger("GitCraft"));
    }

    public GitCredentialDatabaseManager(File pluginFolder, String filePassword, String dbPassword, Logger logger) {
        this.logger = logger;
        try {
            Class.forName("org.h2.Driver");
            this.connection = openConnection(pluginFolder, filePassword, dbPassword);
            initialize();
        } catch (ClassNotFoundException | SQLException e) {
            throw new IllegalStateException("Failed to initialize credentials database", e);
        }
    }

    private Connection openConnection(File pluginFolder, String filePassword, String dbPassword) throws SQLException {
        String dbPath = new File(pluginFolder, "gitcreds").getAbsolutePath();
        try {
            return DriverManager.getConnection(
                    "jdbc:h2:file:" + dbPath + ";CIPHER=AES",
                    "sa",
                    filePassword + " " + dbPassword
            );
        } catch (LinkageError error) {
            if (!isEncryptionUnavailable(error)) {
                throw error;
            }
            File fallback = new File(pluginFolder, "gitcreds_unencrypted");
            logger.log(Level.WARNING, """
                    The bundled H2 encryption support is unavailable on this server \
                    (missing org.h2.store.fs.encrypt.FilePathEncrypt). This usually means the Git-Craft jar \
                    is corrupted or modified. Falling back to an unencrypted local database at {0}. \
                    Credentials in the encrypted database cannot be read and must be entered again. \
                    Re-download Git-Craft from the official release and verify the jar.""", fallback.getAbsolutePath());
            return DriverManager.getConnection("jdbc:h2:file:" + fallback.getAbsolutePath(), "sa", dbPassword);
        }
    }

    private static boolean isEncryptionUnavailable(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            String message = current.getMessage();
            if (message != null && message.contains("org/h2/store/fs/encrypt/FilePathEncrypt")) {
                return true;
            }
        }
        return false;
    }

    private void initialize() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS credentials (
                    id IDENTITY PRIMARY KEY,
                    username VARCHAR NOT NULL,
                    token VARCHAR NOT NULL,
                    salt VARCHAR,
                    email VARCHAR
                );
            """);
            stmt.executeUpdate("ALTER TABLE credentials ADD COLUMN IF NOT EXISTS email VARCHAR");
        }
    }

    public synchronized boolean saveCredentials(String username, String token, String email, boolean withSalt) throws SQLException {
        String salt = withSalt ? generateSalt() : null;
        String tokenToStore = withSalt ? encodeWithSalt(token, salt) : token;
        boolean replaced = false;

        try (Statement stmt = connection.createStatement()) {
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM credentials")) {
                if (rs.next()) {
                    replaced = rs.getInt(1) > 0;
                }
            }
            if (replaced) {
                stmt.executeUpdate("DELETE FROM credentials");
            }
        }

        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO credentials (username, token, salt, email)
                VALUES (?, ?, ?, ?)
            """)) {
            ps.setString(1, username);
            ps.setString(2, tokenToStore);
            ps.setString(3, salt);
            ps.setString(4, email);
            ps.executeUpdate();
        }

        return replaced;
    }

    public synchronized String[] getCredentials() throws SQLException {
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT username, token, salt, email FROM credentials LIMIT 1")) {
            if (!rs.next()) {
                return null;
            }

            String username = rs.getString("username");
            String token = rs.getString("token");
            String salt = rs.getString("salt");
            String email = rs.getString("email");
            if (salt != null) {
                token = decodeWithSalt(token, salt);
            }
            return new String[]{username, token, email};
        }
    }

    public synchronized boolean deleteCredentials() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            return stmt.executeUpdate("DELETE FROM credentials") > 0;
        }
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
        }
    }

    private String generateSalt() {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    private String encodeWithSalt(String token, String salt) {
        byte[] tokenBytes = token.getBytes(StandardCharsets.UTF_8);
        byte[] saltBytes = Base64.getDecoder().decode(salt);
        byte[] result = new byte[tokenBytes.length];
        for (int i = 0; i < tokenBytes.length; i++) {
            result[i] = (byte) (tokenBytes[i] ^ saltBytes[i % saltBytes.length]);
        }
        return Base64.getEncoder().encodeToString(result);
    }

    private String decodeWithSalt(String encoded, String salt) {
        byte[] tokenBytes = Base64.getDecoder().decode(encoded);
        byte[] saltBytes = Base64.getDecoder().decode(salt);
        byte[] result = new byte[tokenBytes.length];
        for (int i = 0; i < tokenBytes.length; i++) {
            result[i] = (byte) (tokenBytes[i] ^ saltBytes[i % saltBytes.length]);
        }
        return new String(result, StandardCharsets.UTF_8);
    }
}
