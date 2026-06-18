module.exports = {
  presets: ['module:@react-native/babel-preset'],
  plugins: [
    [
      'module-resolver',
      {
        root: ['.'],
        extensions: ['.ios.js', '.android.js', '.js', '.ts', '.tsx', '.json'],
        alias: {
          '@domain': './src/domain',
          '@infra': './src/infrastructure',
          '@presentation': './src/presentation',
          '@shared': './src/shared',
          '@di': './src/di',
          '@app': './src/app',
        },
      },
    ],
    // react-native-reanimated must be last
    'react-native-reanimated/plugin',
  ],
};
