// src/app/navigation/AuthNavigator.tsx
import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { CreateVaultScreen } from '@presentation/screens/auth/CreateVaultScreen';
import { UnlockVaultScreen } from '@presentation/screens/auth/UnlockVaultScreen';
import { useVault } from '@app/providers/VaultProvider';

export type AuthStackParamList = {
  Unlock: undefined;
  CreateVault: undefined;
};

const Stack = createNativeStackNavigator<AuthStackParamList>();

export function AuthNavigator() {
  const { vaultExists } = useVault();
  return (
    <Stack.Navigator screenOptions={{ headerShown: false }}>
      {vaultExists ? (
        <Stack.Screen name="Unlock"      component={UnlockVaultScreen} />
      ) : (
        <Stack.Screen name="CreateVault" component={CreateVaultScreen} />
      )}
    </Stack.Navigator>
  );
}
