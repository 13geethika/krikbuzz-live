export default function Tabs({ tabs, value, onChange, label = 'Match sections' }) {
  const selectByKey = (event) => {
    const buttons = Array.from(event.currentTarget.querySelectorAll('[role="tab"]'))
    const currentIndex = buttons.indexOf(document.activeElement)
    if (currentIndex < 0) return

    let nextIndex = currentIndex
    if (event.key === 'ArrowRight') nextIndex = (currentIndex + 1) % buttons.length
    if (event.key === 'ArrowLeft') nextIndex = (currentIndex - 1 + buttons.length) % buttons.length
    if (event.key === 'Home') nextIndex = 0
    if (event.key === 'End') nextIndex = buttons.length - 1
    if (nextIndex === currentIndex) return

    event.preventDefault()
    buttons[nextIndex]?.focus()
    buttons[nextIndex]?.click()
  }

  return (
    <div className="tabs" role="tablist" aria-label={label} onKeyDown={selectByKey}>
      {tabs.map((tab) => (
        <button
          aria-controls={`${tab.id}-panel`}
          aria-selected={value === tab.id}
          className={`tab ${value === tab.id ? 'tab--active' : ''}`}
          id={`${tab.id}-tab`}
          key={tab.id}
          onClick={() => onChange(tab.id)}
          role="tab"
          tabIndex={value === tab.id ? 0 : -1}
          type="button"
        >
          <span>{tab.label}</span>
          {tab.count !== undefined && <span className="tab__count">{tab.count}</span>}
        </button>
      ))}
    </div>
  )
}
