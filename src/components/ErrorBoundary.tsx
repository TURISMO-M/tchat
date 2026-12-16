import React from 'react';

interface ErrorBoundaryState {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends React.Component<
  { children: React.ReactNode },
  ErrorBoundaryState
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return {
      hasError: true,
      message: error.message || 'An unexpected error occurred.',
    };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="flex h-full w-full flex-col items-center justify-center bg-[#140f23] p-6 text-center text-[#f3effc]">
          <div className="max-w-md rounded-2xl border border-[#5a5270] bg-[#211936] p-6 shadow-xl">
            <h2 className="text-lg font-bold text-[#8937E8]">
              Something went wrong
            </h2>
            <p className="mt-2 break-words text-xs text-[#b6aecb]">
              {this.state.message}
            </p>
            <button
              type="button"
              onClick={() => this.setState({ hasError: false, message: '' })}
              className="mt-4 rounded-full bg-[#8937E8] px-5 py-2 text-xs font-bold text-white"
            >
              Try Again
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
