import {
  createContext,
  useCallback,
  useContext,
  useMemo,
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

let nextId = 1;

export function FlashMessageProvider({ children }: { children: ReactNode }) {
  const [messages, setMessages] = useState<FlashMessage[]>([]);

  const pushMessage = useCallback((variant: FlashVariant, text: string) => {
    const id = nextId++;
    setMessages((prev) => [...prev, { id, variant, text }]);
  }, []);

  const dismissMessage = useCallback((id: number) => {
    setMessages((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const clearMessages = useCallback(() => {
    setMessages([]);
  }, []);

  const value = useMemo(
    () => ({ messages, pushMessage, dismissMessage, clearMessages }),
    [messages, pushMessage, dismissMessage, clearMessages],
  );

  return (
    <FlashMessageContext.Provider value={value}>
      {children}
    </FlashMessageContext.Provider>
  );
}

export function useFlashMessages(): FlashMessageContextValue {
  const ctx = useContext(FlashMessageContext);
  if (!ctx) {
    throw new Error("useFlashMessages must be used within FlashMessageProvider");
  }
  return ctx;
}
