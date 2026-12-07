// The page that holds a preview kept current by adocent watch.
//
// Each rendering is loaded into a frame of its own, out of sight behind the one shown, with its images and
// its own scripts, and it is shown only once it is laid out. Updating the shown page in place would fight
// the scripts a rendering carries, which rebuild parts of the page after it loads.
//
// What the page knows is one session, which every event replaces with the session that follows it. The
// transitions below each take a session and give the next one, drawing what changed on the way.

import { anchored, flashed, type Signed, signed, tinted } from './blocks.js'
import { cardShown } from './card.js'
import { type StreamOpener, type Subscription, subscribed } from './connection.js'
import { indexed, type Located } from './marks.js'
import { followingFragments, linked } from './navigation.js'
import { isElement } from './nodes.js'
import { type Fetcher, FRAME_RULES, homed, overlaid, styled } from './overlay.js'
import { iconed, type Page, pageOf } from './page.js'
import { described, isStale, listed, noted, panelShown, type Status } from './panel.js'
import {
  type Chosen,
  changesPlaced,
  changesRemoved,
  markedElement,
  markersPlaced,
  markersRemoved,
  markFor,
  measuredChanges,
  targetOf,
  viewMarked,
} from './rails.js'
import { decoded, type Finding, type Rendering, type WatchState } from './state.js'

/** What the preview needs of the browser it runs in. */
export interface Browser {
  readonly stream: StreamOpener
  readonly fetched: Fetcher
  // Loads an address into a frame in place of what it holds, without adding a history entry.
  readonly navigated: (frame: HTMLIFrameElement, url: string) => void
}

interface Loading {
  readonly rendering: Rendering
  readonly frame: number
}

interface Session {
  readonly state: WatchState | undefined
  readonly located: Located
  readonly shown: number
  readonly shownUpdate: number | undefined
  readonly loading: Loading | undefined
  readonly stopped: boolean
  readonly connected: boolean
  // What opened the panel or the card, named so that it outlives the marks drawn again on every state.
  readonly openedBy: number | undefined
  readonly comparedBy: string | undefined
  readonly pressedOutside: boolean
}

type Transition = (session: Session) => Session

interface Preview {
  readonly page: Page
  readonly overlay: HTMLElement
  readonly frameRules: Promise<string>
  readonly navigated: (frame: HTMLIFrameElement, url: string) => void
  readonly apply: (transition: Transition) => void
  readonly read: () => Session
  readonly close: () => void
}

const BLANK: string = 'about:blank'

const MARK_CLASSES: readonly string[] = ['adocent-marker', 'adocent-stretch', 'adocent-cut']

const INITIAL: Session = {
  state: undefined,
  located: new Map(),
  shown: -1,
  shownUpdate: undefined,
  loading: undefined,
  stopped: false,
  connected: false,
  openedBy: undefined,
  comparedBy: undefined,
  pressedOutside: false,
}

const frameAt = (preview: Preview, index: number): HTMLIFrameElement | undefined => preview.page.frames[index]

const shownDocument = (preview: Preview, session: Session): Document | null =>
  frameAt(preview, session.shown)?.contentDocument ?? null

const statusOf = (session: Session): Status => ({
  state: session.state,
  stopped: session.stopped,
  connected: session.connected,
  showing: session.shown >= 0,
})

// ---------------------------------------------------------------- the card comparing a mark's runs

const compared = (preview: Preview, session: Session, chosen: Chosen | undefined): Session => {
  shownDocument(preview, session)
    ?.querySelector(':scope #adocent-changes .adocent-active')
    ?.classList.remove('adocent-active')
  if (chosen === undefined) {
    preview.page.card.toggleAttribute('hidden', true)
    return { ...session, comparedBy: undefined }
  }
  chosen.element.classList.add('adocent-active')
  cardShown(preview.page, chosen.drawn, chosen.element, session.state?.rendering?.marks[0]?.path)
  return { ...session, comparedBy: chosen.key }
}

const toggledComparison = (preview: Preview, session: Session, chosen: Chosen): Session =>
  compared(preview, session, session.comparedBy === chosen.key ? undefined : chosen)

const changesAfter = (preview: Preview, session: Session): Session => {
  const doc: Document | null = shownDocument(preview, session)
  const rendering: Rendering | undefined = session.state?.rendering
  changesRemoved(doc)
  preview.page.ruler.replaceChildren()
  if (doc === null || rendering === undefined) {
    preview.page.ruler.toggleAttribute('hidden', true)
    return compared(preview, session, undefined)
  }
  const marks: ReturnType<typeof measuredChanges> = measuredChanges(
    doc,
    session.located,
    rendering.changes,
    rendering.pictures,
  )
  preview.page.ruler.toggleAttribute('hidden', marks.length === 0)
  const keys: readonly string[] =
    marks.length === 0
      ? []
      : changesPlaced(
          doc,
          preview.page.ruler,
          { marks, update: rendering.update, active: session.comparedBy },
          (chosen: Chosen): void => {
            preview.apply((next: Session): Session => toggledComparison(preview, next, chosen))
          },
        )
  const isKept: boolean = keys.some((key: string): boolean => key === session.comparedBy)
  return isKept ? session : compared(preview, session, undefined)
}

// ---------------------------------------------------------------- the dots and the findings panel

const markersAfter = (preview: Preview, session: Session): Session => {
  const doc: Document | null = shownDocument(preview, session)
  if (doc === null) {
    return session
  }
  const findings: readonly Finding[] | undefined = session.state?.lint?.findings
  if (findings === undefined) {
    markersRemoved(doc)
    return session
  }
  const { panel }: Page = preview.page
  const active: number | undefined = panel.hasAttribute('hidden') ? undefined : session.openedBy
  const drawn: readonly number[] = markersPlaced(
    doc,
    { findings, located: session.located, stale: isStale(session.state), active },
    (mark: number): void => {
      preview.apply(
        (next: Session): Session => opened(preview, next, panel.hasAttribute('hidden') || next.openedBy !== mark, mark),
      )
    },
  )
  const isKept: boolean = drawn.some((mark: number): boolean => mark === active)
  return isKept ? session : { ...session, openedBy: undefined }
}

// Opens or closes the panel. A dot that opens it is remembered, so the same dot closes it again.
function opened(preview: Preview, session: Session, isOpen: boolean, by?: number): Session {
  panelShown(preview.page, isOpen)
  return markersAfter(preview, { ...session, openedBy: isOpen ? by : undefined })
}

const placed = (preview: Preview, session: Session): Session => markersAfter(preview, changesAfter(preview, session))

const elementFor = (preview: Preview, session: Session, finding: Finding): Element | null => {
  const doc: Document | null = shownDocument(preview, session)
  return doc === null ? null : markedElement(doc, markFor(session.located, finding))
}

const revealed = (preview: Preview, finding: Finding): void => {
  const element: Element | null = elementFor(preview, preview.read(), finding)
  if (element === null) {
    return
  }

  targetOf(element).scrollIntoView({ block: 'center' })
  flashed(element)
}

const refreshed = (preview: Preview, session: Session): Session => {
  noted(preview.page, statusOf(session))
  described(preview.page, statusOf(session))
  listed(preview.page, session.state, (finding: Finding): ((finding: Finding) => void) | undefined =>
    elementFor(preview, session, finding) === null
      ? undefined
      : (chosen: Finding): void => {
          revealed(preview, chosen)
        },
  )
  return placed(preview, session)
}

// ---------------------------------------------------------------- closing what is open

const closedAll = (preview: Preview, session: Session): Session => {
  const uncompared: Session = compared(preview, session, undefined)
  return preview.page.panel.hasAttribute('hidden') ? uncompared : opened(preview, uncompared, false)
}

const escaped = (preview: Preview, session: Session, event: KeyboardEvent): Session =>
  event.key === 'Escape' ? closedAll(preview, session) : session

// A click outside the panel or the card closes it, but only a press and a release that both land
// outside: a selection dragged out of the panel isn't a click away from it. A mark beside the text
// toggles what it opened by its own click, so it never counts as outside.
const isSame = (element: Element, node: Node | null): boolean => node !== null && element.isSameNode(node)

const isOutside = (preview: Preview, event: Event): boolean =>
  !event
    .composedPath()
    .some(
      (target: EventTarget): boolean =>
        isElement(target) &&
        (isSame(target, preview.page.panel.parentElement) ||
          isSame(target, preview.page.card) ||
          MARK_CLASSES.some((name: string): boolean => target.classList.contains(name))),
    )

const pressed = (preview: Preview, session: Session, event: Event): Session => ({
  ...session,
  pressedOutside: isOutside(preview, event),
})

const released = (preview: Preview, session: Session, event: Event): Session => {
  const closed: Session = session.pressedOutside && isOutside(preview, event) ? closedAll(preview, session) : session
  return { ...closed, pressedOutside: false }
}

// ---------------------------------------------------------------- loading and showing

const load = (preview: Preview, session: Session, rendering: Rendering): Session => {
  const frame: number = session.shown === 0 ? 1 : 0
  const target: HTMLIFrameElement | undefined = frameAt(preview, frame)
  if (target !== undefined) {
    preview.navigated(target, rendering.url + globalThis.location.hash)
  }
  return { ...session, loading: { rendering, frame } }
}

const twoFrames = (): Promise<void> =>
  new Promise((resolve: () => void): void => {
    globalThis.requestAnimationFrame((): void => {
      globalThis.requestAnimationFrame((): void => {
        resolve()
      })
    })
  })

const listening = (preview: Preview, view: Window): void => {
  const on = (type: string, transition: (session: Session, event: Event) => Session): void => {
    view.addEventListener(
      type,
      (event: Event): void => {
        preview.apply((session: Session): Session => transition(session, event))
      },
      {
        passive: true,
      },
    )
  }
  on('resize', (session: Session): Session => placed(preview, session))
  view.addEventListener('keydown', (event: KeyboardEvent): void => {
    preview.apply((session: Session): Session => escaped(preview, session, event))
  })
  on('pointerdown', (session: Session, event: Event): Session => pressed(preview, session, event))
  on('pointerup', (session: Session, event: Event): Session => released(preview, session, event))
  on('scroll', (session: Session): Session => {
    viewMarked(preview.page.ruler, view)
    return compared(preview, session, undefined)
  })
}

const DEFAULT_TITLE: string = 'adocent watch'

// Keeps the reading position of the rendering shown so far, shows the new one in its place, and tints
// what the new one changed.
const carriedOver = (before: HTMLIFrameElement | undefined, frame: HTMLIFrameElement, view: Window): void => {
  const after: readonly Signed[] = signed(view.document)
  const beforeView: Window | null = before?.contentWindow ?? null
  const previous: readonly Signed[] | undefined = beforeView === null ? undefined : signed(beforeView.document)
  if (beforeView !== null && previous !== undefined) {
    anchored(beforeView, view, previous, after)
  }
  frame.classList.add('adocent-shown')
  before?.classList.remove('adocent-shown')
  if (previous !== undefined) {
    tinted(previous, after)
  }
}

// The window of a frame whose load is the one awaited.
const awaitedView = (preview: Preview, session: Session, frame: HTMLIFrameElement): Window | undefined => {
  const view: Window | null = frame.contentWindow
  const loading: Loading | undefined = session.loading
  return view !== null && loading !== undefined && frameAt(preview, loading.frame) === frame ? view : undefined
}

const shownAs = (preview: Preview, session: Session, frame: HTMLIFrameElement, rendering: Rendering): Session => {
  const shown: Session = refreshed(preview, {
    ...session,
    shown: preview.page.frames.indexOf(frame),
    shownUpdate: rendering.update,
    loading: undefined,
  })
  const latest: Rendering | undefined = shown.state?.rendering
  return latest === undefined || latest.update === rendering.update ? shown : load(preview, shown, latest)
}

/** A rendering laid out in its frame, with the rules its marks are drawn with. */
interface Settled {
  readonly frame: HTMLIFrameElement
  readonly rendering: Rendering
  readonly rules: string
}

const swapped = (preview: Preview, session: Session, { frame, rendering, rules }: Settled): Session => {
  const view: Window | undefined = awaitedView(preview, session, frame)
  if (view === undefined) {
    return session
  }
  const doc: Document = view.document
  styled(doc, rules)
  const before: HTMLIFrameElement | undefined = frameAt(preview, session.shown)
  carriedOver(before, frame, view)
  preview.page.badge.ownerDocument.querySelector('title')?.replaceChildren(doc.title === '' ? DEFAULT_TITLE : doc.title)
  iconed(preview.page.badge.ownerDocument, doc)
  listening(preview, view)
  homed(preview.overlay, doc)
  linked(frame)
  if (before !== undefined) {
    preview.navigated(before, BLANK)
  }
  return shownAs(preview, session, frame, rendering)
}

const fontsReady = (doc: Document): Promise<unknown> => ('fonts' in doc ? doc.fonts.ready : Promise.resolve())

const settled = async (
  preview: Preview,
  frame: HTMLIFrameElement,
  doc: Document,
  rendering: Rendering,
): Promise<void> => {
  const [, rules]: readonly [unknown, string] = await Promise.all([fontsReady(doc), preview.frameRules])
  await twoFrames()
  preview.apply(
    (session: Session): Session =>
      session.loading?.rendering.update === rendering.update
        ? swapped(preview, session, { frame, rendering, rules })
        : session,
  )
}

const framed = (preview: Preview, index: number): void => {
  const frame: HTMLIFrameElement | undefined = frameAt(preview, index)
  const doc: Document | null = frame?.contentDocument ?? null
  const loading: Loading | undefined = preview.read().loading
  if (frame !== undefined && doc !== null && loading?.frame === index && doc.URL !== BLANK) {
    void settled(preview, frame, doc, loading.rendering)
  }
}

// ---------------------------------------------------------------- states sent by the server

const stop = (preview: Preview, session: Session): Session => {
  if (session.stopped) {
    return session
  }
  preview.close()
  return refreshed(preview, { ...session, stopped: true })
}

const locatedFor = (session: Session, state: WatchState): Located =>
  session.state !== undefined && session.state.rendering?.update === state.rendering?.update
    ? session.located
    : indexed(state.rendering?.marks ?? [])

const received = (preview: Preview, session: Session, text: string): Session => {
  const state: WatchState = decoded(text)
  const next: Session = { ...session, state, located: locatedFor(session, state) }
  const { rendering }: WatchState = state
  const loaded: Session =
    rendering !== undefined && rendering.update !== session.shownUpdate && session.loading === undefined
      ? load(preview, next, rendering)
      : next
  return state.stopped ? stop(preview, loaded) : refreshed(preview, loaded)
}

const wired = (preview: Preview): void => {
  const { page, apply }: Preview = preview
  page.badge.addEventListener('click', (): void => {
    apply((session: Session): Session => opened(preview, session, page.panel.hasAttribute('hidden')))
  })
  page.closer.addEventListener('click', (): void => {
    apply((session: Session): Session => opened(preview, session, false))
  })
  page.cardCloser.addEventListener('click', (): void => {
    apply((session: Session): Session => compared(preview, session, undefined))
  })
  for (const [index, frame] of page.frames.entries()) {
    frame.addEventListener('load', (): void => {
      framed(preview, index)
    })
  }
  globalThis.addEventListener('keydown', (event: KeyboardEvent): void => {
    apply((session: Session): Session => escaped(preview, session, event))
  })
  globalThis.addEventListener('pointerdown', (event: PointerEvent): void => {
    apply((session: Session): Session => pressed(preview, session, event))
  })
  globalThis.addEventListener('pointerup', (event: PointerEvent): void => {
    apply((session: Session): Session => released(preview, session, event))
  })
  followingFragments()
}

/**
 * Starts the preview in the page that holds it.
 * @param doc the page.
 * @param browser how states are received and the stylesheets read.
 */
export const started = (doc: Document, browser: Browser): void => {
  const page: Page = pageOf(doc)
  const cell: { current: Session } = { current: INITIAL }
  const apply = (transition: Transition): void => {
    // eslint-disable-next-line functional/immutable-data -- the page's one mutable cell: each event replaces the session the next one starts from
    cell.current = transition(cell.current)
  }
  const preview: Preview = {
    page,
    overlay: overlaid(page, browser.fetched),
    frameRules: browser.fetched(FRAME_RULES),
    navigated: browser.navigated,
    apply,
    read: (): Session => cell.current,
    close: (): void => {
      subscription.close()
    },
  }
  const subscription: Subscription = subscribed(
    (text: string): void => {
      apply((session: Session): Session => received(preview, session, text))
    },
    (isOpen: boolean): void => {
      apply((session: Session): Session => refreshed(preview, { ...session, connected: isOpen }))
    },
    browser.stream,
  )
  wired(preview)
  apply((session: Session): Session => refreshed(preview, session))
}
