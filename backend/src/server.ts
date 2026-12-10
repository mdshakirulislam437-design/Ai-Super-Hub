import { createApp } from './app.ts';
import { loadEnvironment } from './config/environment.ts';
import { SafeLogger } from './utils/logger.ts';

const env = loadEnvironment();
const logger = new SafeLogger(false);
const app = createApp({ env, logger });

const server = app.listen(env.port, () => {
  logger.info('AI Super Hub Backend started', {
    message: `Listening on port ${env.port} (${env.nodeEnv})`
  });
});

function shutdown(signal: string): void {
  logger.info(`Received ${signal}, shutting down HTTP server`);
  server.close(() => {
    process.exit(0);
  });
}

process.on('SIGTERM', () => shutdown('SIGTERM'));
process.on('SIGINT', () => shutdown('SIGINT'));
