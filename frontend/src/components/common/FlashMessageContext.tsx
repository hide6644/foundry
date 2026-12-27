import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";

export type FlashVariant = "success" | "error" | "info";

export interface FlashMessage {
  id: number;
  variant: FlashVariant;
  text: string;
}

interface FlashMessageContextValue {
  messages: FlashMessage[];
  pushMessage: (variant: FlashVariant, text: string) => void;
  dismissMessage: (id: number) => void;
  clearMessages: () => void;
}

const FlashMessageContext = createContext<FlashMessageContextValue | null>(null);
const AUTO_DISMISS_MS = 5000;

let nextId = 1;

export function FlashMessageProvider({ children }: { children: ReactNode }) {
  const [messages, setMessages] = useState<FlashMessage[]>([]);
  const timersRef = useRef<Map<number, ReturnType<typeof setTimeout>>>(new Map());

  const clearTimer = useCallback((id: number) => {
    const timer = timersRef.current.get(id);
    if (timer !== undefined) {
      clearTimeout(timer);
      timersRef.current.delete(id);
    }
  }, []);

  const dismissMessage = useCallback(
    (id: number) => {
      clearTimer(id);
      setMessages((prev) => prev.filter((item) => item.id !== id));
    },
    [clearTimer],
  );

  const pushMessage = useCallback((variant: FlashVariant, text: string) => {
    const id = nextId++;
    setMessages((prev) => [...prev, { id, variant, text }]);
    if (variant === "success" || variant === "info") {
      const timer = setTimeout(() => {
        timersRef.current.delete(id);
        setMessages((prev) => prev.filter((item) => item.id !== id));
      }, AUTO_DISMISS_MS);
      timersRef.current.set(id, timer);
    }
  }, []);

  const clearMessages = useCallback(() => {
    for (const timer of timersRef.current.values()) {
      clearTimeout(timer);
    }
    timersRef.current.clear();
    setMessages([]);
  }, []);

  useEffect(() => {
    const timers = timersRef.current;
    return () => {
      for (const timer of timers.values()) {
        clearTimeout(timer);
      }
      timers.clear();
    };
  }, []);

  const value = useMemo(
    () => ({ messages, pushMessage, dismissMessage, clearMessages }),
    [messages, pushMessage, dismissMessage, clearMessages],
  );

  return <FlashMessageContext.Provider value={value}>{children}</FlashMessageContext.Provider>;
}

export function useFlashMessages(): FlashMessageContextValue {
  const ctx = useContext(FlashMessageContext);
  if (!ctx) {
    throw new Error("useFlashMessages must be used within FlashMessageProvider");
  }
  return ctx;
}
