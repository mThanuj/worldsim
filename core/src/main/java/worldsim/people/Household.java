package worldsim.people;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A family unit sharing a home. Membership is changed only through {@link Population}. */
public final class Household {

    private final int id;
    private final List<Human> members = new ArrayList<>();

    Household(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    /** Members in the order they joined. */
    public List<Human> members() {
        return Collections.unmodifiableList(members);
    }

    public int size() {
        return members.size();
    }

    void add(Human human) {
        members.add(human);
    }

    void remove(Human human) {
        members.remove(human);
    }
}
