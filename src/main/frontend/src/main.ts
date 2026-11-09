// Starts the preview in the page that loads this module, with the browser's own event source, fetch, and
// frame navigation.

import { started } from './controller.js'

const fetched = async (url: string): Promise<string> => {
  const response: Response = await fetch(url)
  return response.text()
}

started(document, {
  stream: (url: string): EventSource => new EventSource(url),
  fetched,
  navigated: (frame: HTMLIFrameElement, url: string): void => {
    frame.contentWindow?.location.replace(url)
  },
})
