package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;

/**
 * Address
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class Address {
    private String streetName;
    private Integer houseNumber;
    private String houseLetter;
    private String houseAddition;
    private String postalcode;
    private String city;

    /**
     * Default constructor
     */
    public Address() {
    }

    public Address(
            String streetName,
            Integer houseNumber,
            String houseLetter,
            String houseAddition,
            String postalcode,
            String city
    ) {
        setStreetName(streetName);
        setHouseNumber(houseNumber);
        setHouseLetter(houseLetter);
        setHouseAddition(houseAddition);
        setPostalcode(postalcode);
        setCity(city);
    }

    public void setHouseNumber(Integer houseNumber) {
        this.houseNumber = houseNumber;
    }

    public void setHouseLetter(String houseLetter) {
        if (isNotEmptyString(houseLetter)) {
            this.houseLetter = houseLetter;
        } else {
            this.houseLetter = null;
        }
    }

    public void setHouseAddition(String houseAddition) {
        if (isNotEmptyString(houseAddition)) {
            this.houseAddition = houseAddition;
        } else {
            this.houseAddition = null;
        }
    }

    public void setPostalcode(String postalcode) {
        if (isNotEmptyString(postalcode)) {
            this.postalcode = postalcode.toUpperCase().replaceAll("\\s", "");
        } else {
            this.postalcode = null;
        }
    }

    public void setCity(String city) {
        if (isNotEmptyString(city)) {
            this.city = getFormattedName(city);
        } else {
            this.city = null;
        }
    }

    public Integer getHouseNumber() {
        return this.houseNumber;
    }

    public String getHouseLetter() {
        return this.houseLetter;
    }

    public String getHouseAddition() {
        return this.houseAddition;
    }

    public String getPostalcode() {
        return this.postalcode;
    }

    public String getCity() {
        return this.city;
    }

    @Override
    public String toString() {
        return "Address(" + getAddress() + ")";
    }

    // Get formated address
    public String getAddress() {
        String streetAddress = getStreetAddress();
        if (streetAddress == null) {
            return "Onbekend adres";
        }
        StringBuilder stringBuilder = new StringBuilder(streetAddress);

        if (this.postalcode != null || this.city != null) {
            stringBuilder.append(",");
        }
        if (this.postalcode != null) {
            stringBuilder.append(" ");
            stringBuilder.append(this.postalcode);
        }
        if (this.city != null) {
            stringBuilder.append(" ");
            stringBuilder.append(this.city);
        }

        return stringBuilder.toString();
    }

    // Get the street with the house number, letter and addition. Null when the street is unknown.
    public String getStreetAddress() {
        if (this.streetName == null) {
            return null;
        }
        StringBuilder stringBuilder = new StringBuilder(this.streetName);

        if (this.houseNumber != null) {
            stringBuilder.append(" ");
            stringBuilder.append(this.houseNumber);
            if (this.houseLetter != null) {
                stringBuilder.append(" ");
                stringBuilder.append(this.houseLetter);
            }
            if (this.houseAddition != null) {
                stringBuilder.append(" ");
                stringBuilder.append(this.houseAddition);
            }
        }

        return stringBuilder.toString();
    }

    // Setters
    public void setStreetName(String streetName) {
        if (isNotEmptyString(streetName)) {
            this.streetName = getFormattedName(streetName);
        } else {
            this.streetName = null;
        }
    }

    // Getters
    public String getStreetName() {
        return this.streetName;
    }

    // Support function for (Street/City) names to remove double white spaces and make every thing
    // lower space, except the first letter of every word
    private String getFormattedName(String name) {
        String[] words = name.trim().toLowerCase().split("\\s+");
        StringBuilder stringBuilder = new StringBuilder();

        for (String word : words) {
            stringBuilder.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(" ");
        }

        return stringBuilder.toString().trim();
    }

    // Check used to see if address (String) item is filled in/usefull
    private boolean isNotEmptyString(String string) {
        // Return true if string is not null, empty and doesnt only contain spaces
        return string != null && !string.trim().isEmpty();
    }
}
