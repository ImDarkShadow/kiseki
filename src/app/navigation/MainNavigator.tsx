// src/app/navigation/MainNavigator.tsx
import React from 'react';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { YearInPixelsScreen } from '@presentation/screens/yearInPixels/YearInPixelsScreen';
import { StorylineScreen }    from '@presentation/screens/storyline/StorylineScreen';
import { SearchScreen }       from '@presentation/screens/search/SearchScreen';
import { SettingsScreen }     from '@presentation/screens/settings/SettingsScreen';
import { HomeScreen }         from '@presentation/screens/home/HomeScreen';
import { DayViewScreen }      from '@presentation/screens/dayView/DayViewScreen';
import { EntryEditorScreen }  from '@presentation/screens/editor/EntryEditorScreen';
import { COLORS } from '@presentation/theme/colors';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';
import type { NavigatorScreenParams } from '@react-navigation/native';

export type MainTabParamList = {
  Home:         undefined;
  Storyline:    undefined;
  YearInPixels: undefined;
  Search:       { tag?: string } | undefined;
  Settings:     undefined;
};

export type MainStackParamList = {
  Tabs: NavigatorScreenParams<MainTabParamList> | undefined;
  DayView: { date: string };
  EntryEditor: { date: string; entryId?: string };
};

const Tab   = createBottomTabNavigator<MainTabParamList>();
const Stack = createNativeStackNavigator<MainStackParamList>();

const TAB_ICONS: Record<string, { name: string }> = {
  Home:         { name: 'home' },
  Storyline:    { name: 'reorder' },
  YearInPixels: { name: 'grid-view' },
  Search:       { name: 'search' },
  Settings:     { name: 'settings' },
};

const TAB_LABELS: Record<string, string> = {
  Home:         'Home',
  Storyline:    'Timeline',
  YearInPixels: 'Pixels',
  Search:       'Search',
  Settings:     'Settings',
};

function TabNavigator() {
  return (
    <Tab.Navigator
      screenOptions={({ route }) => ({
        headerShown: false,
        tabBarStyle: {
          backgroundColor: COLORS.surface,
          borderTopColor: COLORS.outlineVariant + '20',
          borderTopWidth: 1,
          height: 72,
          paddingBottom: 8,
          paddingTop: 8,
        },
        tabBarActiveTintColor:   COLORS.primary,
        tabBarInactiveTintColor: COLORS.outline,
        tabBarLabelStyle: {
          fontSize: 11,
          fontWeight: '500',
          letterSpacing: 0.5,
          marginTop: 2,
        },
        tabBarLabel: TAB_LABELS[route.name] ?? route.name,
        tabBarIcon: ({ color, focused }) => {
          const iconName = TAB_ICONS[route.name]?.name ?? 'circle';
          return (
            <MaterialIcons
              name={iconName}
              size={22}
              color={color}
              style={focused ? { opacity: 1 } : { opacity: 0.7 }}
            />
          );
        },
      })}
    >
      <Tab.Screen name="Home"         component={HomeScreen} />
      <Tab.Screen name="Storyline"    component={StorylineScreen} />
      <Tab.Screen name="YearInPixels" component={YearInPixelsScreen} />
      <Tab.Screen name="Search"       component={SearchScreen} />
      <Tab.Screen name="Settings"     component={SettingsScreen} />
    </Tab.Navigator>
  );
}

export function MainNavigator() {
  return (
    <Stack.Navigator screenOptions={{ headerShown: false }}>
      <Stack.Screen name="Tabs"        component={TabNavigator} />
      <Stack.Screen name="DayView"     component={DayViewScreen} />
      <Stack.Screen name="EntryEditor" component={EntryEditorScreen}
        options={{ presentation: 'modal' }} />
    </Stack.Navigator>
  );
}
