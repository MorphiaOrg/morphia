package taglets;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

import com.sun.source.doctree.DocTree;

/**
 * A Javadoc taglet that renders a notice indicating that the tagged element is experimental. When the element is also annotated with
 * {@code @MorphiaExperimental}, the notice names the experimental feature the element belongs to.
 */
public class ExperimentalTaglet extends DocTaglet {
    private static final String ANNOTATION = "dev.morphia.annotations.internal.MorphiaExperimental";

    /** Creates a new instance. */
    public ExperimentalTaglet() {
    }

    @Override
    public Set<Location> getAllowedLocations() {
        return EnumSet.allOf(Location.class);
    }

    @Override
    public String getName() {
        return "morphia.experimental";
    }

    @Override
    public String toString(List<? extends DocTree> tags, Element element) {
        if (tags.isEmpty()) {
            return null;
        }

        String text = "<div class=\"deprecationBlock\"><span class=\"deprecatedLabel\">%s</span>"
                + " <div class=\"deprecationComment\">%s</div> </div>";
        return String.format(text, getHeader(), getMessage(feature(element)));
    }

    private String getMessage(String feature) {
        String message = "This is an experimental item.  Its function and presence are subject to change.  Feedback on features and "
                + "usability extremely welcome.";
        return feature == null ? message : message + "  Experimental feature: <code>" + feature + "</code>.";
    }

    /**
     * Finds the feature named by the element's {@code @MorphiaExperimental} annotation. The annotation is matched by name since the
     * taglet can't depend on the annotations module.
     *
     * @param element the documented element
     * @return the feature's name, or null if the element isn't annotated
     */
    static String feature(Element element) {
        if (element == null) {
            return null;
        }
        for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
            TypeElement type = (TypeElement) mirror.getAnnotationType().asElement();
            if (type.getQualifiedName().contentEquals(ANNOTATION)) {
                for (var entry : mirror.getElementValues().entrySet()) {
                    ExecutableElement key = entry.getKey();
                    AnnotationValue value = entry.getValue();
                    if (key.getSimpleName().contentEquals("value") && value.getValue() instanceof VariableElement constant) {
                        return constant.getSimpleName().toString();
                    }
                }
            }
        }
        return null;
    }

    @Override
    protected String getHeader() {
        return "Developer note.";
    }

    @Override
    protected String getBaseDocURI() {
        return null;
    }
}
