import { setupWorker } from 'msw/browser';
import { handlersByService } from './handlers';
import type { Layanan } from './enabled';

export async function startMock(services: Layanan[]) {
  const worker = setupWorker(...services.flatMap((s) => handlersByService[s]));
  await worker.start({ onUnhandledRequest: 'bypass', quiet: false });
  console.info(`[MSW] mock aktif untuk: ${services.join(', ')}`);
}
