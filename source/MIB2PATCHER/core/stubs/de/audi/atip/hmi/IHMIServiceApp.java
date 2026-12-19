package de.audi.atip.hmi;

import de.audi.atip.hmi.modelaccess.ChoiceModelApp;
import de.audi.atip.hmi.modelaccess.LabelModelApp;
import de.audi.atip.hmi.modelaccess.ButtonModelApp;

/** Compile-only stub. The real interface lives in lsd.jxe. */
public interface IHMIServiceApp {
    ButtonModelApp getButtonModel(int id);

    ChoiceModelApp getChoiceModel(int modelId);

    LabelModelApp getLabelModel(int id);
}
