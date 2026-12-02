package service;

import model.GrayImage;
import model.Student;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Trains an LBPH model from the enrolled face images and maps predictions back to students. */
public class FaceRecognitionService {

    /** student == null means "unknown person". */
    public record Match(Student student, double distance) {
        public boolean isKnown() {
            return student != null;
        }
    }

    private final FaceStore store;
    private volatile LbphRecognizer recognizer = new LbphRecognizer();
    private volatile Map<Integer, Student> byLabel = Map.of();

    public FaceRecognitionService(FaceStore store) {
        this.store = store;
    }

    /**
     * (Re)builds the model. The database primary key (students.id) is used as the LBPH label.
     * @return number of students that have at least one face image
     */
    public int train(List<Student> students) throws IOException {
        LbphRecognizer fresh = new LbphRecognizer();
        Map<Integer, Student> labels = new HashMap<>();
        for (Student s : students) {
            List<GrayImage> samples = store.load(s.getStudentId());
            if (samples.isEmpty()) {
                continue;
            }
            for (GrayImage img : samples) {
                fresh.addSample(img, s.getId());
            }
            labels.put(s.getId(), s);
        }
        this.recognizer = fresh;
        this.byLabel = labels;
        return labels.size();
    }

    public Match recognize(GrayImage face, double threshold) {
        LbphRecognizer.Prediction p = recognizer.predict(face);
        Student s = byLabel.get(p.label());
        if (s != null && p.distance() < threshold) {
            return new Match(s, p.distance());
        }
        return new Match(null, p.distance());
    }
}
