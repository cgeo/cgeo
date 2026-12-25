package cgeo.geocaching.utils.formulas;

import cgeo.geocaching.location.Geopoint;
import static cgeo.geocaching.utils.formulas.FormulaException.ErrorType.OTHER;
import static cgeo.geocaching.utils.formulas.FormulaException.ErrorType.WRONG_PARAMETER_COUNT;

import androidx.annotation.NonNull;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.commons.lang3.tuple.ImmutableTriple;

/** Utility functions for calculations with coordinates */
public class CoordinateFormulaUtils {

    private CoordinateFormulaUtils() {
        // no instance
    }

    /**
     * Calculate a coordinate from parameters
     * @param vars variable values (only needed if parameters are formulas)
     * @param param parameters
     * @return Geopoint value
     */
    public static Value coordinate(final Function<String, Value> vars, final ValueList param) {
        if (param.size() == 2 && param.get(0).isDouble() && param.get(1).isDouble()) {
            final double lat = param.get(0).getAsDouble();
            final double lon = param.get(1).getAsDouble();
            checkValidity(lat, lon);
            return Value.of(new Geopoint(lat, lon));
        } else if (param.size() == 2) {
            return Value.of(evaluateCoordinateFormula(vars, param.getAsString(0, ""), param.getAsString(1, "")));
        } else if (param.size() == 4) {
            param.assertCheckTypes((v, i) -> v.isDouble(), i -> "double", false);
            final double lat = param.get(0).getAsDouble() + Math.abs(param.get(1).getAsDouble() / 60d);
            final double lon = param.get(2).getAsDouble() + Math.abs(param.get(3).getAsDouble() / 60d);
            checkValidity(lat, lon);
            return Value.of(new Geopoint(lat, lon));
        } else if (param.size() == 6) {
            param.assertCheckTypes((v, i) -> v.isDouble(), i -> "double", false);
            final double lat = param.get(0).getAsDouble() + Math.abs(param.get(1).getAsDouble() / 60d) + Math.abs(param.get(2).getAsDouble() / 3600d);
            final double lon = param.get(3).getAsDouble() + Math.abs(param.get(4).getAsDouble() / 60d) + Math.abs(param.get(5).getAsDouble() / 3600d);
            checkValidity(lat, lon);
            return Value.of(new Geopoint(lat, lon));
        } else {
            throw new FormulaException(WRONG_PARAMETER_COUNT, "2, 4 or 6", "", param.size());
        }
    }

    @NonNull
    public static Set<String> getNeededVariablesForFormula(final List<Value> constantParamValues) {
        final Set<String> neededVars = new HashSet<>();

        final Set<String> stringParams = constantParamValues.stream().filter(Objects::nonNull).filter(v -> !v.isNumeric()).map(Value::getAsString).collect(Collectors.toSet());
        boolean isLon = false;
        for (final String formulaStringCandidate : stringParams) {
            try {
                neededVars.addAll(DegreeFormula.compile(formulaStringCandidate, isLon).getNeededVars());
                isLon = !isLon;
            } catch (FormulaException fe) {
                //ignore; string is no valid formula
            }
        }

        return neededVars;
    }

    public static Value latitude(final ValueList param) {
        param.assertCheckCount(1, 1, false);
        param.assertCheckType(0, Value::isCoordinate, "Coordinate", false);
        return Value.of(param.get(0).getAsCoordinate().getLatitude());
    }

    public static Value longitude(final ValueList param) {
        param.assertCheckCount(1, 1, false);
        param.assertCheckType(0, Value::isCoordinate, "Coordinate", false);
        return Value.of(param.get(0).getAsCoordinate().getLongitude());
    }

    /**
     * Calculates the geopoint projected from a given start coordinate using a distance and a bearing.
     * @param param parameters: (0) start geopoint, (1) distance in meters, (2) bearing in degree
     * @return the projected Geopoint value
     */
    public static Value projection(final ValueList param) {
        param.assertCheckCount(3, 3, false);
        param.assertCheckType(0, Value::isCoordinate, "Coordinate", false);
        param.assertCheckType(1, Value::isDouble, "Double", false);
        param.assertCheckType(2, Value::isDouble, "Double", false);

        //Geopoint#project expects the distance in km, while this function's parameter is in meters
        return Value.of(param.get(0).getAsCoordinate().project(param.get(2).getAsDouble(), param.get(1).getAsDouble() / 1000d));
    }

    /**
     * Calculates the distance (in km) between two coordinates.
     * @param param parameters: (0) first geopoint, (1) second geopoint
     * @return the distance in m as a Double value
     */
    public static Value distance(final ValueList param) {
        param.assertCheckCount(2, 2, false);
        param.assertCheckTypes((v, i) -> v.isCoordinate(), i -> "Coordinate", false);

        return Value.of(param.get(0).getAsCoordinate().distanceTo(param.get(1).getAsCoordinate()) * 1000);
    }

    /**
     * Calculates the bearing (in degrees) between two coordinates.
     * @param param parameters: (0) first geopoint, (1) second geopoint
     * @return the bearing in degrees as a Double value
     */
    public static Value bearing(final ValueList param) {
        param.assertCheckCount(2, 2, false);
        param.assertCheckTypes((v, i) -> v.isCoordinate(), i -> "Coordinate", false);

        return Value.of(param.get(0).getAsCoordinate().bearingTo(param.get(1).getAsCoordinate()));
    }


    private static Geopoint evaluateCoordinateFormula(final Function<String, Value> vars, final String latFormula, final String lonFormula) {
        final double lat = evaluateDegreeFormula(vars, latFormula, false);
        final double lon = evaluateDegreeFormula(vars, lonFormula, true);
        return new Geopoint(lat, lon);
    }

    private static double evaluateDegreeFormula(final Function<String, Value> vars, final String degreeFormula, final boolean lonCoord) {
        final DegreeFormula df = DegreeFormula.compile(degreeFormula, lonCoord);
        final ImmutableTriple<Double, CharSequence, Boolean> result = df.evaluate(vars);
        if (result.left == null) {
            throw new FormulaException(OTHER, "incomplete: " + result.middle);
        }
        return result.left;
    }

    private static void checkValidity(final double lat, final double lon) {
        if (!Geopoint.isValidLatitude(lat)) {
            throw new FormulaException(OTHER, "invalid lat: " + lat + " (must be between -90 and 90)");
        }
        if (!Geopoint.isValidLongitude(lon)) {
            throw new FormulaException(OTHER, "invalid lon: " + lon + " (must be between -180 and 180)");
        }
    }


}
