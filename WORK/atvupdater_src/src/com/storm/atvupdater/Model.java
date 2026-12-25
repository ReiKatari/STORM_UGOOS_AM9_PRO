package com.storm.atvupdater;

import java.util.ArrayList;
import java.util.List;

public class Model {
    public static class ApkVariant {
        public String url;
        public String label;
        public String version;
        public String sizeLabel;
        public int score;
        public boolean isTv;
        public boolean isArm64;
        public boolean isArmV7;
        public boolean isPreRelease;
    }

    public static class AppEntry {
        public int postId;
        public String slug = "";
        public String title = "";
        public String modified = "";
        public String postUrl = "";
        public List<Integer> categories = new ArrayList<>();
        public List<ApkVariant> variants = new ArrayList<>();
        public ApkVariant bestVariant;
        public String hintPackage = "";
        public String resolvedPackage = "";
        public String installedVersionName = "";
        public long installedVersionCode = 0;
        public String installedDate = "";
        public String installedVariantUrl = "";
        public boolean isInstalled = false;
        public boolean isSystemApp = false;
        public boolean isStormManaged = false;
        public boolean hasUpdate = false;
    }
}
