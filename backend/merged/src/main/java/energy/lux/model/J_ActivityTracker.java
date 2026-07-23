package energy.lux.model;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import org.apache.commons.lang3.tuple.Triple;

/**
 * J_ActivityTracker
 */	

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(
	    fieldVisibility = Visibility.ANY,
	    getterVisibility = Visibility.NONE,
	    isGetterVisibility = Visibility.NONE,
	    setterVisibility = Visibility.NONE,
	    creatorVisibility = Visibility.NONE
	)
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public abstract class J_ActivityTracker implements I_StoreStatesAndReset {

	public int eventIndex = 0;
	protected int eventIndexStored =0;
	
    /**
     * Default constructor
     */
    public J_ActivityTracker() {
    }
    
    public void storeStatesAndReset() {
    	eventIndexStored = eventIndex;
    	eventIndex = 0;
    }
    
    public void restoreStates() {
    	eventIndex = eventIndexStored;
	}
} 
