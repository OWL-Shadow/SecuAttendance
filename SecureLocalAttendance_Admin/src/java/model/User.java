package attendance.model;

import java.io.Serializable;

public abstract class User implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;
    
    protected String userId;
    protected String fullName;
    protected String email;
    protected String passwordHash;

    public User(String userId, String fullName, String email) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
    }

    @Override
    public String getId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public abstract String getRole();
}
