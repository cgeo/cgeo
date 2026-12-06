package cgeo.geocaching.utils.formulas;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class VariableListTest {

    private VariableList createTestInstance() {
        return new VariableList();
    }

    private VariableList createInstanceWithStandardFill() {
        final VariableList cv = createTestInstance();
        cv.addVariable("a", "1", 5);
        cv.addVariable("b", "a", 5);
        cv.addVariable("c", "b", 5);
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");
        return cv;
    }

    @Test
    public void simpleAdd() {
        final VariableList cv = createTestInstance();
        assertVariableList(cv);
        cv.addVariable("a", "2", 0);
        assertVariableList(cv, "a", "f:2");
        cv.addVariable("b", "3", 0);
        assertVariableList(cv, "b", "f:3", "a", "f:2");
        cv.addVariable("c", "3", 5);
        assertVariableList(cv, "b", "f:3", "a", "f:2", "c", "f:3");
    }

    @Test
    public void isWorthAddingWithoutLoss() {
        final VariableList cv = createTestInstance();
        cv.addVariable("a", "1", 0);
        cv.addVariable("b", "", 0);

        //blank values only add variables which don't exist yet
        assertThat(cv.isWorthAddingWithoutLoss("c", "", null)).isTrue();
        assertThat(cv.isWorthAddingWithoutLoss("c", " ", null)).isTrue();
        assertThat(cv.isWorthAddingWithoutLoss("a", "", null)).isFalse();
        assertThat(cv.isWorthAddingWithoutLoss("b", "", null)).isFalse();

        //values are added to new or empty variables, and only overwrite unchanged ones
        assertThat(cv.isWorthAddingWithoutLoss("c", "3", null)).isTrue();
        assertThat(cv.isWorthAddingWithoutLoss("b", "3", null)).isTrue();
        assertThat(cv.isWorthAddingWithoutLoss("a", "3", null)).isFalse();
        assertThat(cv.isWorthAddingWithoutLoss("a", "3", "1")).isTrue();
        assertThat(cv.isWorthAddingWithoutLoss("a", "3", "2")).isFalse();
    }

    @Test
    public void simpleRemove() {
        final VariableList cv = createInstanceWithStandardFill();
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");

        cv.removeVariable("d"); //nonexisting
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");

        cv.removeVariable("a");
        assertVariableList(cv, "b", "f:a", "c", "f:b");
    }

    @Test
    public void simpleChange() {
        final VariableList cv = createInstanceWithStandardFill();
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");

        cv.changeVariable("d", "5"); //nonexisting
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");

        cv.changeVariable("b", "5"); //nonexisting
        assertVariableList(cv, "a", "f:1", "b", "f:5", "c", "f:b");
    }

    @Test
    public void addExisting() {
        final VariableList cv = createInstanceWithStandardFill();
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");

        cv.addVariable("b", "5", 0); //add BEFORE old var
        assertVariableList(cv, "b", "f:5", "a", "f:1", "c", "f:b");

        cv.addVariable("b", "6", 5); ///add AFTER old var
        assertVariableList(cv, "a", "f:1", "c", "f:b", "b", "f:6");
    }

    @Test
    public void addUnknown() {
        final VariableList cv = createInstanceWithStandardFill();
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");

        final String name = cv.addVariable(null, "5", 1); //add BEFORE old var
        assertThat(name).isEqualTo("_1");
        assertVariableList(cv, "a", "f:1", "_1", "f:5", "b", "f:a", "c", "f:b");
    }

    @Test
    public void sort() {
        final VariableList cv = createInstanceWithStandardFill();
        assertVariableList(cv, "a", "f:1", "b", "f:a", "c", "f:b");

        cv.sortVariables((s1, s2) -> -s1.compareTo(s2)); //sort backwards
        assertVariableList(cv, "c", "f:b", "b", "f:a", "a", "f:1");
    }

    @Test
    public void nextChar() {
        final VariableList cv = createTestInstance();
        assertThat(cv.getLowestMissingChar()).isEqualTo('A');
        cv.addVariable("A", "");
        assertThat(cv.getLowestMissingChar()).isEqualTo('B');
        cv.addVariable("B", "");
        assertThat(cv.getLowestMissingChar()).isEqualTo('C');
        cv.removeVariable("A");
        cv.addVariable("A", "");
    }

    @Test
    public void tidyUp() {
        final VariableList cv = createTestInstance();
        cv.addVariable("B", "C");
        cv.addVariable("A", "B");
        cv.addVariable("E", "F");
        cv.addVariable("D", "");
        cv.addVariable("F", "G");

        cv.tidyUp(Arrays.asList("A", "K"));

        //D is removed (empty and no uses), C, G and K are added with empty formulas, list is sorted
        assertVariableList(cv,
                "A", "f:B", "B", "f:C", "C", "f:", "E", "f:F", "F", "f:G", "G", "f:", "K", "f:");

    }


    @Test
    public void addWithoutFormulaKeepsStateWhenNoLongerNeeded() {
        final VariableList cv = createTestInstance();
        cv.addVariable("A", null);
        final String unnamed = cv.addVariable(null, "A");
        assertVariableList(cv, unnamed, "f:A", "A", "f:");

        // A is no longer needed by any other variable, it must stay in the list with its state
        cv.changeVariable(unnamed, "");
        assertVariableList(cv, unnamed, "f:", "A", "f:");
        assertThat(cv.getEntries()).extracting(e -> e.varname).containsExactly(unnamed, "A");

        cv.changeVariable(unnamed, "A");
        cv.removeVariable(unnamed);
        assertVariableList(cv, "A", "f:");
    }

    @Test
    public void setEntriesWithoutFormula() {
        final VariableList cv = createTestInstance();
        cv.setEntries(Arrays.asList(new VariableList.VariableEntry(1, "A", null), new VariableList.VariableEntry(2, "B", "A")));
        cv.changeVariable("B", "");
        assertVariableList(cv, "A", "f:", "B", "f:");
    }

    /**
     * expectedParams syntax: pure string = expected var, prefix with f: to assert formula
     */
    private void assertVariableList(final VariableList cv, final String... expectedParams) {
        final List<String> vars = new ArrayList<>();
        String currentVar = null;
        for (String p : expectedParams) {
            if (p.startsWith("f:")) {
                assertThat(Objects.requireNonNull(cv.getState(currentVar)).getFormulaString()).as("Formula for var '" + currentVar + "'").isEqualTo(p.substring(2));
            } else {
                currentVar = p;
                vars.add(p);
            }
        }
        assertThat(cv.asList()).containsExactlyElementsOf(vars);
        assertThat(cv.asSet()).containsExactlyInAnyOrderElementsOf(vars);
    }


}
