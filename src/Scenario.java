import java.util.HashMap;
import java.util.Map;

public class Scenario {
    private String title;
    private String startSceneId;
    private Map<String, SceneNode> scenes;

    public Scenario(String title, String startSceneId) {
        this.title = title;
        this.startSceneId = startSceneId;
        this.scenes = new HashMap<>();
    }

    public void addScene(SceneNode scene) {
        scenes.put(scene.getId(), scene);
    }

    public SceneNode getScene(String id) {
        return scenes.get(id);
    }

    public String getTitle() {
        return title;
    }

    public String getStartSceneId() {
        return startSceneId;
    }

    public Map<String, SceneNode> getScenes() {
        return scenes;
    }
}