import { docs } from '@/.source'
import { loader } from 'fumadocs-core/source'
import { i18n } from './i18n'

const raw = docs.toFumadocsSource()
const files =
  typeof raw.files === 'function'
    ? (raw.files as unknown as () => typeof raw.files)()
    : raw.files

export const source = loader({
  baseUrl: '/docs',
  i18n,
  source: { files },
})
