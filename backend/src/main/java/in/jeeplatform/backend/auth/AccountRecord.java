package in.jeeplatform.backend.auth;

record AccountRecord(long id, String role, String email, String passwordHash, String displayName, String status,
        boolean mustChangePassword) {

    boolean isActive() {
        return "ACTIVE".equals(status);
    }
}
