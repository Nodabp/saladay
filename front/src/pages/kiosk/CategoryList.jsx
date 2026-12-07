export default function CategoryList({ categories, selectedId, onSelect }) {
    return (
        <nav className="sticky top-0 z-30 bg-canvas/95 pt-4 pb-3">
            <div className="no-scrollbar flex gap-2 overflow-x-auto px-5 py-1">
                {categories.map((cat) => {
                    const selected = selectedId === cat.id;
                    return (
                        <button
                            key={cat.id}
                            type="button"
                            onClick={() => onSelect(cat.id)}
                            aria-pressed={selected}
                            className={`h-12 shrink-0 rounded-full px-6 text-base font-bold transition active:scale-95 ${
                                selected ? "bg-brand text-white shadow-pop" : "bg-white text-[#3b4a40] shadow-chip"
                            }`}
                        >
                            {cat.name}
                        </button>
                    );
                })}
            </div>
        </nav>
    );
}
