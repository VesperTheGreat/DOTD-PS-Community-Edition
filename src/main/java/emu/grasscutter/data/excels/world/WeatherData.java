package emu.grasscutter.data.excels.world;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import emu.grasscutter.game.props.ClimateType;
import lombok.Getter;

@ResourceType(name = "WeatherExcelConfigData.json")
public class WeatherData extends GameResource {
    @Getter private int areaID;
    @Getter private int weatherAreaId;
    @Getter private String maxHeightStr;
    @Getter private int gadgetID;
    @Getter private boolean isDefaultValid;
    @Getter private int priority;
    @Getter private String profileName;
    @Getter private ClimateType defaultClimate;
    @Getter private boolean isUseDefault;
    @Getter private int sceneID;

    /**
     * The weather value this area defaults to ("Weather_Rainy", "Weather_Sunny", ...). The
     * 7.1 client export ships the column under the obfuscated name HEKNCMDDIBK; official
     * dumps call it TemplateName. SetSceneWeatherAreaReq keys its climate off this value.
     */
    @SerializedName(value = "templateName", alternate = "HEKNCMDDIBK")
    @Getter private String templateName;

    @Override
    public int getId() {
        return this.areaID;
    }
}
