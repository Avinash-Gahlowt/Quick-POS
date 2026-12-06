import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.pos.app',
  appName: 'POS',
  webDir: 'dist',
  server: { androidScheme: 'http' }
};

export default config;
