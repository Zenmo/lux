import faviconUrl from './assets/favicon.svg?url'

export function setFavicon() {
    let link = document.querySelector<HTMLLinkElement>('link[rel="icon"]')

    if (!link) {
        link = document.createElement('link')
        link.rel = 'icon'
        document.head.appendChild(link)
    }

    link.href = faviconUrl
}
