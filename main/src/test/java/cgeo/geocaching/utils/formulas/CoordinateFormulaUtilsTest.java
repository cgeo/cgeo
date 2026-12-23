package cgeo.geocaching.utils.formulas;

import cgeo.geocaching.location.Geopoint;
import static cgeo.geocaching.utils.formulas.FormulaException.ErrorType.OTHER;
import static cgeo.geocaching.utils.formulas.FormulaException.ErrorType.WRONG_PARAMETER_COUNT;
import static cgeo.geocaching.utils.formulas.FormulaException.ErrorType.WRONG_TYPE;

import java.util.Set;

import org.assertj.core.data.Offset;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class CoordinateFormulaUtilsTest {

    private static final Offset<Double> DOUBLE_OFFSET = Offset.offset(0.0000001d);
    private static final Offset<Double> COORD_OFFSET = Offset.offset(0.000001d);

    @Test
    public void simple() {
        assertThat(Formula.compile("lon(coord(48;12.345;A;30.123))").evaluate(Formula.toVarProvider("A", 10)).getAsDouble()).isCloseTo(10d + 30.123d / 60, DOUBLE_OFFSET);
    }

    // --- coord() ---

    @Test
    public void coordFromTwoNumericParams() {
        final Value result = CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(48.1d, 11.5d));
        assertThat(result.getAsCoordinate()).isEqualTo(new Geopoint(48.1d, 11.5d));
    }

    @Test
    public void coordFromTwoFormulaStrings() {
        final Value result = CoordinateFormulaUtils.coordinate(Formula.toVarProvider("A", 48), ValueList.ofPlain("NA 12.345", "W13 10.500"));
        assertThat(result.getAsCoordinate()).isEqualTo(new Geopoint(48d + 12.345d / 60, -(13d + 10.500d / 60)));
    }

    @Test
    public void coordFromFourParams() {
        // degree + minutes for lat and lon
        final Value result = CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(48d, 6d, 11d, 30d));
        assertThat(result.getAsCoordinate().getLatitude()).isCloseTo(48d + 6d / 60, DOUBLE_OFFSET);
        assertThat(result.getAsCoordinate().getLongitude()).isCloseTo(11d + 30d / 60, DOUBLE_OFFSET);
    }

    @Test
    public void coordFromSixParams() {
        // degree + minutes + seconds for lat and lon
        final Value result = CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(48d, 6d, 30d, 11d, 30d, 15d));
        assertThat(result.getAsCoordinate().getLatitude()).isCloseTo(48d + 6d / 60 + 30d / 3600, COORD_OFFSET);
        assertThat(result.getAsCoordinate().getLongitude()).isCloseTo(11d + 30d / 60 + 15d / 3600, COORD_OFFSET);
    }

    @Test
    public void coordInvalidLatitudeThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(91d, 11d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(OTHER.name()).hasMessageContaining("lat");
    }

    @Test
    public void coordInvalidLongitudeThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(48d, 181d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(OTHER.name()).hasMessageContaining("lon");
    }

    @Test
    public void coordWrongParamCountThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(48d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(48d, 1d, 2d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.coordinate(v -> Value.EMPTY, ValueList.ofPlain(48d, 1d, 2d, 3d, 4d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
    }

    @Test
    public void getNeededVariablesForFormulaFindsVars() {
        final Set<String> neededVars = CoordinateFormulaUtils.getNeededVariablesForFormula(ValueList.ofPlain("NA 12.345", "-13 B.500").toList());
        assertThat(neededVars).containsExactlyInAnyOrder("A", "B");
    }

    // --- latitude() / longitude() ---

    @Test
    public void latitudeAndLongitude() {
        final Geopoint gp = new Geopoint(48.1d, 11.5d);
        assertThat(CoordinateFormulaUtils.latitude(ValueList.ofPlain(gp)).getAsDouble()).isCloseTo(48.1d, DOUBLE_OFFSET);
        assertThat(CoordinateFormulaUtils.longitude(ValueList.ofPlain(gp)).getAsDouble()).isCloseTo(11.5d, DOUBLE_OFFSET);
    }

    @Test
    public void latitudeWrongTypeThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.latitude(ValueList.ofPlain(5d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
    }

    @Test
    public void longitudeWrongTypeThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.longitude(ValueList.ofPlain(5d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
    }

    @Test
    public void latitudeWrongParamCountThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.latitude(ValueList.ofPlain()))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.latitude(ValueList.ofPlain(new Geopoint(1d, 1d), new Geopoint(2d, 2d))))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
    }

    // --- projection() (projects a geopoint by distance [m] and bearing [degree]) ---

    @Test
    public void projectionProjectsPointRoundTrip() {
        final Geopoint start = new Geopoint(48.1d, 11.5d);
        final double distanceMeters = 5000d;
        final double bearingDegree = 45d;

        final Value result = CoordinateFormulaUtils.projection(ValueList.ofPlain(start, distanceMeters, bearingDegree));
        final Geopoint projected = result.getAsCoordinate();

        assertThat(start.distanceTo(projected)).isCloseTo((float) (distanceMeters / 1000), Offset.offset(0.01f));
        assertThat(start.bearingTo(projected)).isCloseTo((float) bearingDegree, Offset.offset(0.5f));
    }

    @Test
    public void projectionWithZeroDistanceReturnsSamePoint() {
        final Geopoint start = new Geopoint(48.1d, 11.5d);
        final Value result = CoordinateFormulaUtils.projection(ValueList.ofPlain(start, 0d, 90d));
        assertThat(result.getAsCoordinate().getLatitude()).isCloseTo(start.getLatitude(), COORD_OFFSET);
        assertThat(result.getAsCoordinate().getLongitude()).isCloseTo(start.getLongitude(), COORD_OFFSET);
    }

    @Test
    public void projectionWrongTypeThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.projection(ValueList.ofPlain(5d, 1000d, 90d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.projection(ValueList.ofPlain(new Geopoint(1d, 1d), "abc", 90d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.projection(ValueList.ofPlain(new Geopoint(1d, 1d), 1000d, "abc")))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
    }

    @Test
    public void projectionWrongParamCountThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.projection(ValueList.ofPlain(new Geopoint(1d, 1d), 1000d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.projection(ValueList.ofPlain(new Geopoint(1d, 1d), 1000d, 90d, 1d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
    }

    // --- bearing() (angle in degree between two geopoints) ---

    @Test
    public void bearingMatchesGeopointBearingTo() {
        final Geopoint gp1 = new Geopoint(48.1d, 11.5d);
        final Geopoint gp2 = new Geopoint(50.2d, 14.3d);
        final Value result = CoordinateFormulaUtils.bearing(ValueList.ofPlain(gp1, gp2));
        assertThat(result.getAsDouble()).isCloseTo(gp1.bearingTo(gp2), DOUBLE_OFFSET);
    }

    @Test
    public void bearingIsInZeroToThreeSixtyRange() {
        final Geopoint gp1 = new Geopoint(48.1d, 11.5d);
        final Geopoint gp2 = new Geopoint(46.0d, 9.0d);
        final Value result = CoordinateFormulaUtils.bearing(ValueList.ofPlain(gp1, gp2));
        assertThat(result.getAsDouble()).isGreaterThanOrEqualTo(0d).isLessThan(360d);
    }

    @Test
    public void bearingMatchesProjectionRoundTrip() {
        final Geopoint start = new Geopoint(48.1d, 11.5d);
        final double bearingDegree = 123d;
        final Geopoint projected = CoordinateFormulaUtils.projection(ValueList.ofPlain(start, 7500d, bearingDegree)).getAsCoordinate();

        final Value result = CoordinateFormulaUtils.bearing(ValueList.ofPlain(start, projected));
        assertThat(result.getAsDouble()).isCloseTo(bearingDegree, Offset.offset(0.5d));
    }

    @Test
    public void bearingWrongTypeThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.bearing(ValueList.ofPlain(5d, new Geopoint(1d, 1d))))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.bearing(ValueList.ofPlain(new Geopoint(1d, 1d), "abc")))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
    }

    @Test
    public void bearingWrongParamCountThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.bearing(ValueList.ofPlain(new Geopoint(1d, 1d))))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.bearing(ValueList.ofPlain(new Geopoint(1d, 1d), new Geopoint(2d, 2d), new Geopoint(3d, 3d))))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
    }

    // --- distance() (distance between two geopoints, in km) ---

    @Test
    public void distanceBetweenPointsOnEquator() {
        // 1 degree of longitude difference on the equator is ~111.32 km
        final Value result = CoordinateFormulaUtils.distance(ValueList.ofPlain(new Geopoint(0d, 0d), new Geopoint(0d, 1d)));
        assertThat(result.getAsDouble()).isCloseTo(111320d, Offset.offset(2d));
    }

    @Test
    public void distanceOfSamePointIsZero() {
        final Geopoint gp = new Geopoint(48.1d, 11.5d);
        final Value result = CoordinateFormulaUtils.distance(ValueList.ofPlain(gp, gp));
        assertThat(result.getAsDouble()).isCloseTo(0d, Offset.offset(0.0001d));
    }

    @Test
    public void distanceIsSymmetric() {
        final Geopoint gp1 = new Geopoint(48.1d, 11.5d);
        final Geopoint gp2 = new Geopoint(50.2d, 14.3d);
        final double dist1 = CoordinateFormulaUtils.distance(ValueList.ofPlain(gp1, gp2)).getAsDouble();
        final double dist2 = CoordinateFormulaUtils.distance(ValueList.ofPlain(gp2, gp1)).getAsDouble();
        assertThat(dist1).isCloseTo(dist2, Offset.offset(0.0001d));
    }

    @Test
    public void distanceMatchesProjectionRoundTrip() {
        final Geopoint start = new Geopoint(48.1d, 11.5d);
        final double distanceMeters = 7500d;
        final Geopoint projected = CoordinateFormulaUtils.projection(ValueList.ofPlain(start, distanceMeters, 200d)).getAsCoordinate();

        final Value result = CoordinateFormulaUtils.distance(ValueList.ofPlain(start, projected));
        assertThat(result.getAsDouble()).isCloseTo(distanceMeters, Offset.offset(2d));
    }

    @Test
    public void distanceWrongTypeThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.distance(ValueList.ofPlain(new Geopoint(1d, 1d), 5d)))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_TYPE.name());
    }

    @Test
    public void distanceWrongParamCountThrows() {
        assertThatThrownBy(() -> CoordinateFormulaUtils.distance(ValueList.ofPlain(new Geopoint(1d, 1d))))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
        assertThatThrownBy(() -> CoordinateFormulaUtils.distance(ValueList.ofPlain(new Geopoint(1d, 1d), new Geopoint(2d, 2d), new Geopoint(3d, 3d))))
                .isInstanceOf(FormulaException.class).hasMessageContaining(WRONG_PARAMETER_COUNT.name());
    }

    // --- combined via Formula expressions ---

    @Test
    public void formulaCombinesCoordinateFunctions() {
        assertThat(Formula.compile("distance(coord(0;0);coord(0;1))").evaluate().getAsDouble()).isCloseTo(111320d, Offset.offset(2d));
        assertThat(Formula.compile("distance(coord(48.1;11.5);project(coord(48.1;11.5);5000;90))").evaluate().getAsDouble()).isCloseTo(5000d, Offset.offset(2d));
        assertThat(Formula.compile("bear(coord(48.1;11.5);coord(50.2;14.3))").evaluate().getAsDouble()).isCloseTo(new Geopoint(48.1d, 11.5d).bearingTo(new Geopoint(50.2d, 14.3d)), DOUBLE_OFFSET);
    }

}
