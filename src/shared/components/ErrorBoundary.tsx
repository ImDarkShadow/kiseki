// src/shared/components/ErrorBoundary.tsx
import React, { Component, type ReactNode } from 'react';
import { View, Text, StyleSheet, TouchableOpacity } from 'react-native';
import { COLORS } from '@presentation/theme/colors';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

interface Props {
  children: ReactNode;
  onReset?: () => void;
}

interface State {
  hasError: boolean;
  errorMessage: string;
}

export class ErrorBoundary extends Component<Props, State> {
  state: State = {
    hasError: false,
    errorMessage: '',
  };

  static getDerivedStateFromError(error: Error): State {
    return {
      hasError: true,
      errorMessage: error?.message || 'An unexpected error occurred.',
    };
  }

  componentDidCatch(error: Error, errorInfo: React.ErrorInfo) {
    console.error('ErrorBoundary caught error:', error, errorInfo);
  }

  handleReset = () => {
    this.setState({ hasError: false, errorMessage: '' });
    if (this.props.onReset) {
      this.props.onReset();
    }
  };

  render() {
    if (this.state.hasError) {
      return (
        <View style={styles.container}>
          <View style={styles.content}>
            <View style={styles.iconCircle}>
              <MaterialIcons name="shield" size={40} color={COLORS.primary} />
            </View>
            <Text style={styles.title}>An Unexpected Pause</Text>
            <Text style={styles.subtitle}>
              Your data is safe and encrypted in the vault. An unexpected view state occurred.
            </Text>

            {__DEV__ && !!this.state.errorMessage && (
              <View style={styles.devErrorWrap}>
                <Text style={styles.devErrorText} numberOfLines={4}>
                  {this.state.errorMessage}
                </Text>
              </View>
            )}

            <TouchableOpacity
              style={styles.resetBtn}
              onPress={this.handleReset}
              activeOpacity={0.85}
            >
              <MaterialIcons name="refresh" size={20} color={COLORS.onPrimary} />
              <Text style={styles.resetBtnText}>Return to Vault</Text>
            </TouchableOpacity>
          </View>
        </View>
      );
    }

    return this.props.children;
  }
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: COLORS.background,
    justifyContent: 'center',
    alignItems: 'center',
    paddingHorizontal: 28,
  },
  content: {
    alignItems: 'center',
    width: '100%',
    maxWidth: 380,
  },
  iconCircle: {
    width: 80,
    height: 80,
    borderRadius: 40,
    backgroundColor: COLORS.surfaceContainerLow,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '40',
    justifyContent: 'center',
    alignItems: 'center',
    marginBottom: 24,
  },
  title: {
    fontSize: 22,
    fontWeight: '700',
    color: COLORS.primary,
    marginBottom: 10,
    letterSpacing: -0.5,
    textAlign: 'center',
  },
  subtitle: {
    fontSize: 14,
    color: COLORS.onSurfaceVariant,
    lineHeight: 22,
    textAlign: 'center',
    marginBottom: 28,
  },
  devErrorWrap: {
    backgroundColor: COLORS.surfaceContainerHigh,
    padding: 12,
    borderRadius: 8,
    marginBottom: 24,
    width: '100%',
    borderWidth: 1,
    borderColor: COLORS.error + '40',
  },
  devErrorText: {
    fontFamily: 'monospace',
    fontSize: 12,
    color: COLORS.error,
  },
  resetBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.primary,
    paddingHorizontal: 24,
    paddingVertical: 14,
    borderRadius: 12,
    width: '100%',
    justifyContent: 'center',
  },
  resetBtnText: {
    fontSize: 15,
    fontWeight: '600',
    color: COLORS.onPrimary,
    letterSpacing: 0.5,
  },
});
