package energy.lux.LUX_Demo_Model.businesspark;

import com.zenmo.zummon.companysurvey.Survey;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.User;
import energy.lux.loader.gridconnectionbuilders.ZormCompanyBuilder;
import java.util.List;

public class ZormCompanyBuilderBusinesspark extends ZormCompanyBuilder {

    @Override
    protected List<Survey> getSurveys(ProjectSettings project, User user) {
        return SurveyProvider.loadSurveys();
    }
}
