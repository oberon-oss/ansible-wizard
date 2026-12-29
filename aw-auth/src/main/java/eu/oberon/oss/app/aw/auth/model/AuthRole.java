package eu.oberon.oss.app.aw.auth.model;

public record AuthRole(String name, String description, int userCount) {

    public AuthRole(String name, String description) {
        this(name, description, 0);
    }
}