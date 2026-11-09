import { describe, expect, it } from 'vitest'
import { decoded, type WatchState } from '@/state.js'

describe('decoded', () => {
  it('reads every field of a complete state', () => {
    const state: WatchState = decoded(
      JSON.stringify({
        document: 'guide.adoc',
        rendering: {
          update: 3,
          url: '/guide.html?update=3',
          at: '12:00:01',
          marks: [
            ['guide.adoc', 1],
            ['part.adoc', 4],
          ],
          changes: [{ path: 'guide.adoc', line: 2, count: 1, removed: 1, was: ['old'], now: ['new'] }],
        },
        updating: true,
        failure: 'broken',
        linting: true,
        lint: {
          update: 2,
          findings: [{ path: 'guide.adoc', line: 1, column: 3, severity: 'error', rule: 'Rule.Id', message: 'Wrong' }],
        },
        lintFailure: 'lint broke',
        stopped: true,
      }),
    )
    expect(state).toStrictEqual({
      document: 'guide.adoc',
      rendering: {
        update: 3,
        url: '/guide.html?update=3',
        at: '12:00:01',
        marks: [
          { path: 'guide.adoc', line: 1 },
          { path: 'part.adoc', line: 4 },
        ],
        changes: [{ path: 'guide.adoc', line: 2, count: 1, removed: 1, was: ['old'], now: ['new'] }],
      },
      updating: true,
      failure: 'broken',
      linting: true,
      lint: {
        update: 2,
        findings: [{ path: 'guide.adoc', line: 1, column: 3, severity: 'error', rule: 'Rule.Id', message: 'Wrong' }],
      },
      lintFailure: 'lint broke',
      stopped: true,
    })
  })

  it('reads a state without a rendering or a lint as one that has neither', () => {
    const state: WatchState = decoded('{"document":"a.adoc","updating":false,"linting":false,"stopped":false}')
    expect(state.rendering).toBeUndefined()
    expect(state.lint).toBeUndefined()
    expect(state.failure).toBeUndefined()
    expect(state.lintFailure).toBeUndefined()
    expect(state.updating).toBe(false)
  })

  it('reads fields of the wrong type as absent while keeping every mark in its place', () => {
    const state: WatchState = decoded(
      JSON.stringify({
        document: 7,
        rendering: { update: 'one', url: 1, marks: [['a.adoc', 2], 'broken', [3, 'x']], changes: 'none' },
        updating: 'yes',
        failure: false,
        lint: { update: 1, findings: [null, { line: 'x', was: 1 }] },
        stopped: 1,
      }),
    )
    expect(state.document).toBe('')
    expect(state.rendering).toStrictEqual({
      update: 0,
      url: '',
      at: '',
      marks: [
        { path: 'a.adoc', line: 2 },
        { path: '', line: 0 },
        { path: '', line: 0 },
      ],
      changes: [],
    })
    expect(state.lint?.findings).toStrictEqual([
      { path: '', line: 0, column: 0, severity: '', rule: '', message: '' },
      { path: '', line: 0, column: 0, severity: '', rule: '', message: '' },
    ])
    expect(state.updating).toBe(false)
    expect(state.failure).toBeUndefined()
    expect(state.stopped).toBe(false)
  })

  it('reads lines of a change that are not text as absent', () => {
    const state: WatchState = decoded(
      JSON.stringify({ rendering: { changes: [{ path: 'a.adoc', was: ['kept', 3], now: [null, 'new'] }] } }),
    )
    expect(state.rendering?.changes[0]).toStrictEqual({
      path: 'a.adoc',
      line: 0,
      count: 0,
      removed: 0,
      was: ['kept'],
      now: ['new'],
    })
  })

  it('reads a value that is not an object as an empty state', () => {
    expect(decoded('[1, 2]')).toStrictEqual({
      document: '',
      rendering: undefined,
      updating: false,
      failure: undefined,
      linting: false,
      lint: undefined,
      lintFailure: undefined,
      stopped: false,
    })
  })
})
