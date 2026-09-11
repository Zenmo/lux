package energy.lux.LUX_Demo_Model.businesspark;

import java.util.List;

import com.zenmo.zummon.companysurvey.Survey;

import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.User;
import energy.lux.loader.gridconnectionbuilders.ZormCompanyBuilder;

public class ZormCompanyBuilderBusinesspark extends ZormCompanyBuilder {

    @Override
    protected List<Survey> getSurveys(LoaderProjectSettings project, User user) {
        //return super.getSurveys(project, user);
        return SurveyProvider.loadSurveys(); //Temporary
    }
}
