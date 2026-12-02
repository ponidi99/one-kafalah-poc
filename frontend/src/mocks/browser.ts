import { setupWorker } from 'msw/browser';
import { handlersByGroup } from './handlers';
import { ringkasMock } from './enabled';

export async function startMock(groups: string[]) {
  const worker = setupWorker(...groups.flatMap((g) => handlersByGroup[g] ?? []));
  await worker.start({ onUnhandledRequest: 'bypass', quiet: false });
  console.info(`[MSW] mock aktif untuk: ${ringkasMock(groups).join(', ')}`);
}
