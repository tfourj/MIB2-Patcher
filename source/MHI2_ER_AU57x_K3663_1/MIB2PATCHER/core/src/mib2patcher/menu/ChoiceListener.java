package mib2patcher.menu;

/** Reads and stores the value of a ChoiceRow. */
public interface ChoiceListener {
    /** The index of the current value. */
    int current();

    /** The option at index was picked. Runs on the HMI thread. */
    void selected(int index);
}
