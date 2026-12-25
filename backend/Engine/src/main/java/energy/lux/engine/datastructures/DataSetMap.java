package energy.lux.engine.datastructures;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.DataSetConstructor;
import java.io.*;
import java.util.*;

/**
 * DataSetMap
 */
@JsonIgnoreType
public class DataSetMap<E extends Enum<E>> implements Serializable {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    private DataSet[] datasetArray;
    // = new DataSet[OL_EnergyCarriers.values().length]; // Use array with size of
    // all possible energyCarriers; more than strictly needed but memory footprint
    // is negligable anyway.;
    // private EnumSet<OL_EnergyCarriers> enumSet = EnumSet.noneOf(OL_EnergyCarriers.class);
    private final EnumSet<E> enumSet;
    private final Class<E> enumClass;

    /**
     * Default constructor
     */
    public DataSetMap(Class<E> enumClass) {
        this.enumClass = enumClass;
        this.enumSet = EnumSet.noneOf(enumClass);
        this.datasetArray = new DataSet[enumClass.getEnumConstants().length];
        // super(OL_EnergyCarriers.class);
    }

    public void createEmptyDataSets(EnumSet<E> selectedFlows, int size) {
        for (E key : selectedFlows) {
            this.put(key, new DataSet(size));
        }
    }

    public void createNewLiveDataSets(
            EnumSet<E> selectedFlows,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        for (E key : selectedFlows) {
            this.put(key, DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables));
        }
    }

    public DataSet get(E key) {
        var dataset = datasetArray[key.ordinal()];
        if (dataset == null) {
            throw new RuntimeException(String.format("This dataset has not been initialized for option %s", key));
        }
        return dataset;
    }

    public void put(E key, DataSet dataSet) {
        datasetArray[key.ordinal()] = dataSet;
        enumSet.add(key);
    }

    public void clear() {
        datasetArray = new DataSet[enumClass.getEnumConstants().length];
        enumSet.clear();
    }

    public EnumSet<E> keySet() {
        return enumSet;
    }

    @Override
    public String toString() {
        if (this.enumSet.size() == 0) {
            return "{}";
        }
        StringBuilder stringBuilder = new StringBuilder();
        stringBuilder.append('{');
        for (E key : this.enumSet) {
            DataSet value = this.get(key);
            int length = value.toString().length();
            stringBuilder.append(key);
            stringBuilder.append(" = ");
            stringBuilder.append(value.toString().substring(0, min(400, length)));
            stringBuilder.append(", \n");
        }
        stringBuilder.delete(stringBuilder.length() - 4, stringBuilder.length());
        stringBuilder.append('}');
        return stringBuilder.toString();
    }
}
