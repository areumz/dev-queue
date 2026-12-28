import { render } from "@testing-library/react";
import { expect, it, vi } from "vitest";

const replace = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ replace }) }));

import ArticlesRedirect from "./page";

it("/articles는 /home/으로 replace하고 아무것도 그리지 않는다", () => {
  const { container } = render(<ArticlesRedirect />);
  expect(replace).toHaveBeenCalledWith("/home/");
  expect(container).toBeEmptyDOMElement();
});
