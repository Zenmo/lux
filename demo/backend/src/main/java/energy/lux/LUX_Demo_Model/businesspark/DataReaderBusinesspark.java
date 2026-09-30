package energy.lux.LUX_Demo_Model.businesspark;

import java.io.IOException;
import java.nio.file.Path;

import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.datareader.RowReader;
import energy.lux.loader.datarecords.BuildingData;

public class DataReaderBusinesspark extends DataReader {
    @Override
    protected void readBuildingData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, BUILDINGS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                //Create the building data package
                BuildingData b = f_buildingRecordBuilder(r);
                //Determine how each building/address should be loaded in: 2-way split, no houses on the businesspark
                if (b.purpose() != null && !b.purpose().contains("woonfunctie") && b.polygon_area_m2() > 150) {
                    c_companyBuilding_data.add(b);
                }
                else {
                    c_remainingBuilding_data.add(b);
                }
            }
        }
    }
}
