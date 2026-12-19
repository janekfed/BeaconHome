package pl.janekfed.beacondetector;
final class ScanPolicy {
    enum Mode { FAST, BALANCED, LOW }
    static Mode mode(boolean idle,boolean interactive,boolean visible,boolean fastOption,boolean discovering,boolean away,boolean boost) {
        if(idle)return Mode.LOW;
        if(interactive && (boost || away || (visible && (discovering || fastOption))))return Mode.FAST;
        if(away || boost)return Mode.BALANCED;
        return Mode.LOW;
    }
    static long retry(boolean idle,boolean home,boolean away) {
        if(idle && home)return 600_000;
        return away?45_000:120_000;
    }
}
