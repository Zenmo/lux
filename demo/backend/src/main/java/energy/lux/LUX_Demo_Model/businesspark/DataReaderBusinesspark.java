package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.DataReader;
import energy.lux.loader.datarecords.BuildingData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DataReaderBusinesspark extends DataReader {

    @Override
    protected void setBuilding_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM BUILDINGS")) {
            while (rs.next()) {
                String purpose = str(rs, "PURPOSE");
                Double area = dblN(rs, "POLYGON_AREA_M2");
                BuildingData b = f_buildingRecord(rs, purpose);
                boolean isCompany = purpose != null && !purpose.contains("woonfunctie") && area != null && area > 150;
                if (isCompany) c_companyBuilding_data.add(b); else c_remainingBuilding_data.add(b);
            }
        }
    }
}
