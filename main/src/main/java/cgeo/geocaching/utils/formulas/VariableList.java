package cgeo.geocaching.utils.formulas;

import cgeo.geocaching.utils.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

/**
 * Encapsulates a {@link VariableMap} but adds semantic of a list to it
 * (e.g. it includes and maintains ordering).
 * <br>
 * It also maintains modification state and provides hooks for loading and saving a Variable Lists state e.g. for persistence (load-from/store-to DB)
 */
public class VariableList {

    private static final char INVISIBLE_VAR_PREFIX = '_';

    private final VariableMap variableMap = new VariableMap();
    private final List<String> variableList = new ArrayList<>();
    private final Map<String, Long> variablesSet = new HashMap<>();

    private boolean wasModified = false;

    public static class VariableEntry {
        public final long id;
        public final String varname;
        public final String formula;

        public VariableEntry(final long id, final String varname, final String formula) {
            this.id = id;
            this.varname = varname;
            this.formula = formula;
        }
    }

    @Nullable
    public Value getValue(final String var) {
        final VariableMap.VariableState state = getState(var);
        return state == null ? null : state.getResult();
    }

    public boolean contains(final String var) {
        return variablesSet.containsKey(var);
    }

    /** Returns true if the given 'newValue' for the given variable 'var' can/should be added without overriding existing info in list */
    public boolean isWorthAddingWithoutLoss(final String var, final String newValue, @Nullable final String oldValue) {
        final VariableMap.VariableState state = getState(var);
        //if new value is blank, it is only worth adding as a new (empty) variable, so it can be filled in later
        if (StringUtils.isBlank(newValue)) {
            return !contains(var);
        }
        //if there's a new value but not an old value, then it IS worth adding
        if (state == null || StringUtils.isBlank(state.getFormulaString())) {
            return true;
        }
        //if the previous parsing value is known and it is identical to current value, then it is ok to overwrite the old value with the new one
        return oldValue != null && oldValue.equals(state.getFormulaString());
    }

    @Nullable
    public VariableMap.VariableState getState(final String var) {
        return variableMap.get(var);
    }

    public void setRangeIndex(final String var, final int rangeIndex) {
        this.variableMap.setRangeIndex(var, rangeIndex);
    }

    public int size() {
        return variableList.size();
    }

    public boolean isEmpty() {
        return size() == 0;
    }

    public List<String> asList() {
        return variableList;
    }

    public Set<String> asSet() {
        return variablesSet.keySet();
    }

    public Map<String, String> toMap() {
        final Map<String, String> result = new HashMap<>();
        for (String varName : variableList) {
            final VariableMap.VariableState state = getState(varName);
            if (null != state) {
                final String varValue = state.getFormulaString();
                result.put(varName, StringUtils.isBlank(varValue) ? "" : varValue);
            }
        }
        return result;
    }

    public void clear() {
        if (variableList.isEmpty()) {
            return;
        }
        variableMap.clear();
        variableList.clear();
        variablesSet.clear();
        wasModified = true;
    }

    @NonNull
    public String addVariable(@Nullable final String var, @Nullable final String formula) {
        return addVariable(var, formula, 0);
    }


    /**
     * puts a new variable into the cache. If same var already exists it is overridden.
     * If varname given is 'null', a nonvisible var name (starting with NONVISIBLE_PREFIX) is created and returned
     */
    @NonNull
    public String addVariable(@Nullable final String var, @Nullable final String formula, final int ppos) {
        int pos = Math.min(variableList.size(), Math.max(0, ppos));
        final String varname = var == null ? variableMap.createNonContainedKey("" + INVISIBLE_VAR_PREFIX) : var;
        if (variablesSet.containsKey(varname)) {
            final int removeIdx = removeVariable(varname);

            if (removeIdx >= 0 && removeIdx < pos) {
                pos--;
            }
        }
        variableMap.put(varname, nonNullFormula(formula));
        variableList.add(pos, varname);
        variablesSet.put(varname, null);
        wasModified = true;
        return varname;
    }

    /**
     * returns true if there actually was a change (var is contained and formula is different), false otherwise
     */
    public boolean changeVariable(final String var, final String formula) {
        if (!variablesSet.containsKey(var) ||
                Objects.equals((variableMap.get(var) == null ? null : variableMap.get(var).getFormulaString()), formula)) {
            return false;
        }
        variableMap.put(var, formula);
        wasModified = true;
        return true;
    }

    /**
     * A variable of this list must not have a null formula in the VariableMap: there, null marks a variable
     * which only exists because another one needs it, and such a variable is dropped from the map
     * when no other variable needs it any more (while it would stay in this list without a state).
     */
    @NonNull
    private static String nonNullFormula(@Nullable final String formula) {
        return formula == null ? "" : formula;
    }

    public static boolean isVisible(final String varname) {
        return !StringUtils.isBlank(varname) && varname.charAt(0) != INVISIBLE_VAR_PREFIX;
    }

    /**
     * returns the list position where variable was removed, or -1 if var was not found
     */
    public int removeVariable(@NonNull final String var) {
        if (!variablesSet.containsKey(var)) {
            return -1;
        }
        final int idx = variableList.indexOf(var);
        variableList.remove(idx);
        variableMap.remove(var);
        variablesSet.remove(var);
        wasModified = true;
        return idx;
    }

    public void sortVariables(final Comparator<String> comp) {
        Collections.sort(variableList, comp);
    }

    /**
     * Tidies up this variable list. This means doing the following things:
     * * remove empty entries without dependency of any other var (or from varsToKeep list)
     * * add empty entries for all missing vars
     * * sorts vars alphabetically
     */
    public void tidyUp(final Collection<String> varsNeeded) {

        final Collection<String> varsNeededNonNull = varsNeeded == null ? Collections.emptySet() : varsNeeded;

        //1. add all missing vars if any
        for (String v : varsNeededNonNull) {
            if (!contains(v)) {
                addVariable(v, "");
            }
        }

        //2. remove empty vars which are not needed by anyone
        final Set<String> toRemove = new HashSet<>();
        for (String v : variableMap.getVars()) {
            if (!varsNeededNonNull.contains(v) && variableMap.isEmptyAndNotNeeded(v)) {
                toRemove.add(v);
            }
        }
        for (String tr : toRemove) {
            removeVariable(tr);
        }

        //3. add empty entries for all vars still missing
        for (String nullVar : variableMap.getNullEntries()) {
            addVariable(nullVar, "");
        }

        //4. sort variables
        sortVariables(TextUtils.COLLATOR::compare);
    }

    public Set<String> getDependentVariables(final Collection<String> variables) {
        return variableMap.calculateDependentVariables(variables);
    }

    public void setEntries(final List<VariableEntry> vars) {
        clear();
        for (VariableEntry entry : vars) {
            if (this.variablesSet.containsKey(entry.varname)) {
                //must be a database error, ignore duplicate variable
                continue;
            }
            variableMap.put(entry.varname, nonNullFormula(entry.formula));
            this.variableList.add(entry.varname);
            this.variablesSet.put(entry.varname, entry.id);
        }
        resetModified();
    }

    public boolean wasModified() {
        return wasModified;
    }

    public void resetModified() {
        wasModified = false;
    }

    public List<VariableEntry> getEntries() {
        final List<VariableEntry> rows = new ArrayList<>();
        for (String v : this.variableList) {
            if (this.variableMap.get(v) == null) {
                continue;
            }
            rows.add(new VariableEntry(
                    this.variablesSet.get(v) == null ? -1 : Objects.requireNonNull(this.variablesSet.get(v)),
                    v, Objects.requireNonNull(this.variableMap.get(v)).getFormulaString()));
        }
        return rows;
    }

    @Nullable
    public Character getLowestMissingChar() {
        if (!asSet().contains("A")) {
            return 'A';
        }
        int lowestContChar = 'A';
        while (lowestContChar < 'Z' && asSet().contains("" + (char) (lowestContChar + 1))) {
            lowestContChar++;
        }
        return lowestContChar == 'Z' ? null : (char) (lowestContChar + 1);
    }

}
