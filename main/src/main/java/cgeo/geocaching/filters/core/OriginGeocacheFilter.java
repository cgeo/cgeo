package cgeo.geocaching.filters.core;

import cgeo.geocaching.connector.ConnectorFactory;
import cgeo.geocaching.connector.IConnector;
import cgeo.geocaching.models.Geocache;
import cgeo.geocaching.storage.SqlBuilder;

import java.util.Arrays;
import java.util.Collection;

public class OriginGeocacheFilter extends ValueGroupGeocacheFilter<IConnector, IConnector> {

    public static OriginGeocacheFilter create(final Collection<IConnector> connectors) {
        return ValueGroupGeocacheFilter.create(GeocacheFilterType.ORIGIN, connectors);
    }

    public static OriginGeocacheFilter create(final IConnector... connectors) {
        // Arrays.asList instead of List.of: List.of would throw on null before create(Collection) can reject it with a clear message
        return create(Arrays.asList(connectors));
    }

    @Override
    public IConnector getRawCacheValue(final Geocache cache) {
        return ConnectorFactory.getConnector(cache);
    }

    @Override
    public IConnector valueFromString(final String stringValue) {
        return ConnectorFactory.getConnectorByName(stringValue);
    }

    @Override
    public String valueToString(final IConnector value) {
        return value.getName();
    }

    public String valueToUserDisplayableValue(final IConnector value) {
        return value.getDisplayName();
    }

    @Override
    public void addToSql(final SqlBuilder sqlBuilder) {
        if (!getValues().isEmpty()) {
            sqlBuilder.openWhere(SqlBuilder.WhereType.OR);
            for (IConnector con : getRawValues()) {
                for (String sqlLikeExp : con.getGeocodeSqlLikeExpressions()) {
                    sqlBuilder.addWhere(sqlBuilder.getMainTableId() + ".geocode LIKE ?", sqlLikeExp);
                }
            }
            sqlBuilder.closeWhere();
        } else {
            sqlBuilder.addWhereTrue();
        }
    }

    public boolean allowsCachesOf(final IConnector connector) {
        return !isFiltering() || getValues().contains(connector);
    }

}
