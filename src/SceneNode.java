import java.util.ArrayList;
import java.util.List;

public class SceneNode {
    private String id;
    private String description;
    private List<Choice> choices;
    private boolean isEnding;

    public SceneNode(String id, String description, boolean isEnding) {
        this.id = id;
        this.description = description;
        this.isEnding = isEnding;
        this.choices = new ArrayList<>();
    }

    public void addChoice(Choice choice) {
        choices.add(choice);
    }

    public String getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public List<Choice> getChoices() {
        return choices;
    }

    public boolean isEnding() {
        return isEnding;
    }
}