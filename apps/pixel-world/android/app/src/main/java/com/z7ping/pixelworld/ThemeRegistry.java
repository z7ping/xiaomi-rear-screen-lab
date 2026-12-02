package com.z7ping.pixelworld;

import java.util.Collections;
import java.util.List;

final class ThemeRegistry {
    private final List<WorldTheme> themes=Collections.singletonList(new CottageTheme());
    List<WorldTheme> all(){return themes;}
    WorldTheme resolve(String id){
        for(WorldTheme theme:themes)if(theme.id().equals(id))return theme;
        return themes.get(0);
    }
}
