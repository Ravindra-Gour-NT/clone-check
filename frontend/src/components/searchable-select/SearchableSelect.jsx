import React, { useEffect, useId, useRef, useState } from "react"
import "./searchable-select.css"

export function SearchableSelect({
  id,
  label,
  options,
  value,
  onChange,
  placeholder = "Search or select...",
  onSearchChange,
  remoteSearch = false,
  loading = false,
  disabled = false,
  required = false,
  emptyMessage = "No options found.",
}) {
  const generatedId = useId()
  const inputId = id ?? `searchable-select-${generatedId}`
  const listId = `${inputId}-options`
  const inputRef = useRef(null)
  const [query, setQuery] = useState("")
  const [open, setOpen] = useState(false)
  const [activeIndex, setActiveIndex] = useState(-1)
  const selectedOption = options.find(
    (option) => String(option.value) === String(value)
  )
  const filteredOptions = remoteSearch
    ? options
    : options.filter((option) =>
        option.label.toLocaleLowerCase().includes(query.trim().toLocaleLowerCase())
      )
  const activeOption = filteredOptions[activeIndex]

  useEffect(() => {
    if (!open && value && selectedOption) setQuery(selectedOption.label)
  }, [open, selectedOption?.label, value])

  const selectOption = (option) => {
    onChange(String(option.value))
    setQuery(option.label)
    setOpen(false)
  }

  const handleInputChange = (event) => {
    const nextQuery = event.target.value
    setQuery(nextQuery)
    setActiveIndex(0)
    setOpen(true)
    onChange("")
    onSearchChange?.(nextQuery)
  }

  const handleKeyDown = (event) => {
    if (event.key === "ArrowDown") {
      event.preventDefault()
      setOpen(true)
      setActiveIndex((index) =>
        index < 0 ? 0 : Math.min(index + 1, filteredOptions.length - 1)
      )
    } else if (event.key === "ArrowUp") {
      event.preventDefault()
      setOpen(true)
      setActiveIndex((index) =>
        index < 0 ? filteredOptions.length - 1 : Math.max(index - 1, 0)
      )
    } else if (event.key === "Enter" && open && activeOption) {
      event.preventDefault()
      selectOption(activeOption)
    } else if (event.key === "Escape") {
      setOpen(false)
      setQuery(selectedOption?.label ?? "")
      if (!value) onSearchChange?.("")
    }
  }

  return (
    <div className="searchable-select">
      <label className="searchable-select__label" htmlFor={inputId}>
        {label}
        {required && <span className="searchable-select__required"> *</span>}
      </label>
      <div className="searchable-select__control">
        <input
          ref={inputRef}
          id={inputId}
          type="text"
          role="combobox"
          aria-autocomplete="list"
          aria-expanded={open}
          aria-controls={listId}
          aria-activedescendant={
            open && activeOption ? `${listId}-option-${activeIndex}` : undefined
          }
          aria-required={required}
          autoComplete="off"
          disabled={disabled}
          required={required}
          placeholder={placeholder}
          value={query}
          onFocus={() => {
            setOpen(true)
            setActiveIndex(-1)
            inputRef.current?.select()
          }}
          onBlur={() => {
            setOpen(false)
          }}
          onChange={handleInputChange}
          onKeyDown={handleKeyDown}
        />
        <svg
          className="searchable-select__chevron"
          viewBox="0 0 20 20"
          fill="none"
          aria-hidden="true"
        >
          <path d="m5 7.5 5 5 5-5" />
        </svg>
        {open && !disabled && (
          <div className="searchable-select__listbox" id={listId} role="listbox">
            {loading ? (
              <div className="searchable-select__message" role="status">
                Searching...
              </div>
            ) : filteredOptions.length ? (
              filteredOptions.map((option, index) => (
                <button
                  key={option.value}
                  id={`${listId}-option-${index}`}
                  type="button"
                  role="option"
                  aria-selected={String(option.value) === String(value)}
                  className={`searchable-select__option ${
                    index === activeIndex ? "is-active" : ""
                  }`}
                  onMouseDown={(event) => event.preventDefault()}
                  onMouseEnter={() => setActiveIndex(index)}
                  onClick={() => selectOption(option)}
                >
                  {option.label}
                </button>
              ))
            ) : (
              <div className="searchable-select__message">{emptyMessage}</div>
            )}
          </div>
        )}
      </div>
    </div>
  )
}
